package io.github.sirschrolli.kingdomsatwar.entity.realm;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Muster;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Krieger eines fremden Reichs: bewacht seinen Posten in der Stammburg, greift an, wer in die Burg eindringt (oder
 * mit dem Reich im Krieg liegt), schlägt Alarm und verfolgt Eindringlinge nur bis an den Rand der Burg. Schützen halten
 * ihre Stellung auf Mauer und Turm, Ritter und Herrscher verlassen den Thronsaal nicht.
 *
 * <p>Seit 2.0 kämpft jede Rolle auf ihre eigene Art, mit Bewegungen, die man kommen sieht
 * ({@link io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter}); was sie gerade tut, erfahren die Zuschauer als Nummer.
 */
public class RealmWarriorEntity extends Monster implements io.github.sirschrolli.kingdomsatwar.entity.boss.PartyBoss, io.github.sirschrolli.kingdomsatwar.war.Courage.Brave {
    /** Die Kennung des Reichs (seit 3.0: daraus kennt auch der Client Farben und Wappen). */
    private static final EntityDataAccessor<String> DATA_REALM = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.STRING);
    /** Wessen Farben er trägt, wenn es nicht die seines Reichs sind (seit Teil 10: Sein Herr huldigt einem anderen). */
    private static final EntityDataAccessor<String> DATA_LIVERY = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.STRING);
    /** Der Zuschlag auf die Lebenskraft wehrhafter Reiche. */
    private static final net.minecraft.resources.Identifier STALWART = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("realm_stalwart");
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.BYTE);
    /** Was er gerade tut (seit 2.0): unten die Nummer der Bewegung + 1 (0: nichts), darüber ein Zähler, damit auch dieselbe neu beginnt. */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.INT);
    /** Merker für das Bild (seit 2.0): {@link #ALERT} … */
    private static final EntityDataAccessor<Byte> DATA_FLAGS = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.BYTE);
    /** Ein Hauptmann mit eigenem Namen (Teil 10): was alle von ihm sehen (leer: keiner). */
    private static final EntityDataAccessor<String> DATA_CAPTAIN = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.STRING);
    /** Er steht in Kampfstellung (im Sattel: mit eingelegter Lanze). */
    private static final int ALERT = 1;
    /** Seine Armbrust ist gespannt. */
    private static final int LOADED = 2;
    /** Sein Setzschild steht im Feld (und nicht mehr auf seinem Rücken). */
    private static final int PLANTED = 4;
    /** Er schleicht. */
    private static final int SNEAKS = 8;
    /** Er rennt um sein Leben (Teil 10). */
    private static final int PANICS = 16;
    /** So lange (Ticks) liegt ein Gefallener da. */
    public static final int FALL_TICKS = 44;
    /** Bis wohin (Blöcke um die Burgmitte) Eindringlinge angegriffen und verfolgt werden. */
    public static final double CASTLE_RADIUS = 44.0;
    private static final double LEASH = 70.0;

    private final WarriorRole role;
    private @Nullable BlockPos post;
    private @Nullable BlockPos castle;
    /** Heerhaufen, zu dem der Krieger gehört (sonst {@code null}: er bewacht seine Burg), und wohin er zieht. */
    private java.util.@Nullable UUID raid;
    private @Nullable BlockPos raidGoal;
    /**
     * Seit 3.0.1: Die Turmwache auf einem Wachturm an der Grenze kennt die Glocke ihres Turms; sie hält nach Feinden ihres Reichs
     * Ausschau, läutet und schickt eine Streife. {@code null}: keine Turmwache.
     */
    private @Nullable BlockPos watch;
    /** Wann die Turmwache zuletzt Alarm geschlagen hat (Spielzeit). */
    private long alarmAt = Long.MIN_VALUE / 2;
    /** Ob die Turmwache schon nachgesehen hat, wem ihr Land gehört (nicht gespeichert: nach jedem Laden einmal). */
    private boolean watchChecked;
    /** Seit 3.0.1: Die Streife eines Wachturms – wohin sie heimkehrt, wen sie jagt und bis wann. */
    private @Nullable BlockPos patrolHome;
    private java.util.@Nullable UUID quarry;
    private long patrolUntil;
    /** Seit 3.0.2: Waffenhilfe – wem der Krieger folgt und bis wann ({@code null}: niemandem). */
    private java.util.@Nullable UUID escortOf;
    private long escortUntil;
    /** Seit 3.0.2: Wie lange der Krieger noch kniet, nachdem er sich ergeben hat (Ticks; 0: kämpft), und wohin er dabei blickt. */
    private int yielded;
    private float yieldYaw;
    /** Wie er kämpft (seit 2.0; nur auf dem Server, die Herrscher haben ihre eigene Art). */
    private io.github.sirschrolli.kingdomsatwar.entity.realm.troop.@Nullable TroopFighter fighter;
    /** Sein Mut (Teil 10). */
    private final io.github.sirschrolli.kingdomsatwar.war.Courage courage = new io.github.sirschrolli.kingdomsatwar.war.Courage(this);
    /** Hauptleute mit Namen (Teil 10): wer er im Verzeichnis ist, ob er schon gefragt wurde und was ihm im Kampf durch den Kopf geht. */
    private java.util.@Nullable UUID captain;
    private boolean enlisted;
    private io.github.sirschrolli.kingdomsatwar.entity.realm.troop.@Nullable CaptainMind mind;
    private int clientActStart;
    /** Sein Setzschild im Feld. */
    private java.util.@Nullable UUID pavise;
    /** Bis dahin (Spielzeit) schießt er mit brennenden Pfeilen. */
    private long fireArrows;
    /** Er kundschaftet nur (nicht gespeichert: Nach dem Laden kämpft er wie jeder andere). */
    private boolean spying;
    /** Seit wann es die Krieger so gibt (steht in der Welt; fehlt die Zahl, stammt er aus der Zeit vor 2.0). */
    private static final int ERA = 2;
    private boolean fromBefore;
    /** Für Tests: nur wer so nah ist, wird getroffen – sonst träfe er die Nachbartests. */
    private double confine = Double.MAX_VALUE;

    public RealmWarriorEntity(EntityType<? extends RealmWarriorEntity> type, Level level, WarriorRole role) {
        super(type, level);
        this.role = role;
        this.stats();
        this.setHealth(this.getMaxHealth());
        this.xpReward = role.xp();
        if (this.navigation instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
        // (die Herrscher kämpfen seit 2.0 auf ihre eigene Art, siehe RealmLordEntity)
        this.fighter = role == WarriorRole.LORD || role.beast() || level.isClientSide() ? null
                : new io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter(this);
        if (this.fighter != null) {
            this.goalSelector.addGoal(3, new FightGoal(this.fighter));
        }
        if (role.patrols()) {
            this.goalSelector.addGoal(6, new PatrolGoal());
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.05f);
        }
        if (role == WarriorRole.LORD) {
            this.setDropChance(EquipmentSlot.MAINHAND, 1.0f);
        }
    }

    /** Leben, Rüstung, Kraft und Tempo nach seiner Rolle. */
    private void stats() {
        this.setBase(Attributes.MAX_HEALTH, this.role.health());
        this.setBase(Attributes.ARMOR, this.role.armor());
        this.setBase(Attributes.ARMOR_TOUGHNESS, this.role.toughness());
        this.setBase(Attributes.ATTACK_DAMAGE, this.role.attack());
        this.setBase(Attributes.MOVEMENT_SPEED, this.role.speed());
        this.setBase(Attributes.KNOCKBACK_RESISTANCE, this.role.knockback());
    }

    /**
     * Er wurde vor 2.0 aufgestellt: Seine Werte von damals stehen in der Welt und gälten sonst für immer. Er bekommt die von heute (verwundet
     * bleibt verwundet) und macht, sobald er sich regt, auf der Burg vielleicht einem der neuen Krieger Platz ({@link Muster#renew}).
     */
    private void refit() {
        if (this.role != WarriorRole.LORD) {
            float share = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
            this.stats();
            this.setHealth(share >= 0.999f ? this.getMaxHealth() : Math.max(1.0f, share * this.getMaxHealth()));
        }
        this.fromBefore = true;
    }

    private void setBase(Holder<Attribute> attribute, double value) {
        var instance = this.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.ARMOR_TOUGHNESS, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        // (gegen Creeper kämpfen sie seit jeher; seit 1.1.4 weichen sie der Lunte aus)
        this.goalSelector.addGoal(1, new io.github.sirschrolli.kingdomsatwar.entity.soldier.DodgeFuseGoal(this));
        this.goalSelector.addGoal(5, new ReturnToPostGoal());
        this.goalSelector.addGoal(5, new MarchGoal());
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, RealmWarriorEntity.class).setAlertOthers(RealmWarriorEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                (target, level) -> this.isIntruder(target)));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, 10, true, false,
                (target, level) -> this.isIntruder(target)));
        // Drachen der Spieler, mit denen das Reich im Krieg liegt: die Schützen holen sie vom Himmel
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity.class,
                10, false, false, (target, level) -> this.isIntruder(target)));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
                (target, level) -> !(target instanceof RealmWarriorEntity) && this.near(target, 14.0)));
        // seit 3.0.2: Wer einen Verbündeten des Reichs angreift, den greifen seine Krieger an
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class, 10, true, false,
                (target, level) -> this.defendsAlly(target)));
    }

    public WarriorRole role() {
        return this.role;
    }

    // =====================================================================================
    // Was er gerade tut (seit 2.0)
    // =====================================================================================

    /** Wie er kämpft ({@code null}: auf dem Client und bei den Herrschern). */
    public io.github.sirschrolli.kingdomsatwar.entity.realm.troop.@Nullable TroopFighter fighter() {
        return this.fighter;
    }

    @Override
    public io.github.sirschrolli.kingdomsatwar.war.Courage courage() {
        return this.courage;
    }

    /** Rennt er gerade um sein Leben? */
    public boolean isPanicking() {
        return this.flag(PANICS);
    }

    public void setPanicking(boolean panics) {
        this.flag(PANICS, panics);
    }

    // =====================================================================================
    // Hauptleute mit Namen (Teil 10)
    // =====================================================================================

    /** Wer er im Verzeichnis der Hauptleute ist ({@code null}: einer ohne Namen). */
    public java.util.@Nullable UUID captainId() {
        return this.captain;
    }

    /** Was ihm im Kampf durch den Kopf geht ({@code null}: ein gewöhnlicher Krieger; nur auf dem Server). */
    public io.github.sirschrolli.kingdomsatwar.entity.realm.troop.@Nullable CaptainMind mind() {
        return this.mind;
    }

    /** Name, Rang, Narben, Waffe – was jeder sieht ({@code null}: einer ohne Namen). */
    public io.github.sirschrolli.kingdomsatwar.war.captain.@Nullable CaptainBadge badge() {
        return this.role == WarriorRole.CAPTAIN ? io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge.read(this.entityData.get(DATA_CAPTAIN)) : null;
    }

    private static final net.minecraft.resources.Identifier RANK = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("captain_rank");

    /** Aus einem Burghauptmann wird dieser Hauptmann: Name, Gesicht, Waffe, und je höher sein Rang, desto mehr Kraft. */
    public void lead(ServerLevel level, io.github.sirschrolli.kingdomsatwar.war.captain.Captain captain) {
        boolean first = !captain.id().equals(this.captain);
        this.captain = captain.id();
        this.enlisted = true;
        this.entityData.set(DATA_CAPTAIN, captain.badge().write());
        if (first || this.mind == null) {
            this.arm(captain);
        }
        boolean bear = captain.quirk() == io.github.sirschrolli.kingdomsatwar.war.captain.Quirk.BEAR;
        float share = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
        this.grow(Attributes.MAX_HEALTH, 0.10 * (captain.level() - 1) + (bear ? 0.35 : 0.0));
        this.grow(Attributes.ATTACK_DAMAGE, 0.05 * (captain.level() - 1));
        this.setHealth(Math.max(1.0f, share * this.getMaxHealth()));
        if (first && this.raid != null && captain.quirk() == io.github.sirschrolli.kingdomsatwar.war.captain.Quirk.HOUNDS) {
            this.bringHounds(level);
        }
    }

    private void grow(Holder<Attribute> attribute, double by) {
        var instance = this.getAttribute(attribute);
        if (instance != null) {
            instance.addOrReplacePermanentModifier(new AttributeModifier(RANK, by, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** Er greift zu seiner Waffe. */
    private void arm(io.github.sirschrolli.kingdomsatwar.war.captain.Captain captain) {
        this.goalSelector.removeAllGoals(goal -> goal instanceof FightGoal);
        this.fighter = new io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter(this, captain.kit());
        this.goalSelector.addGoal(3, new FightGoal(this.fighter));
        this.mind = new io.github.sirschrolli.kingdomsatwar.entity.realm.troop.CaptainMind(this.fighter, captain);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (captain.kit()) {
            case HALBERD -> io.github.sirschrolli.kingdomsatwar.registry.Armory.STEEL_HALBERD.get();
            case AXES -> ModItems.STEEL_AXE.get();
            default -> ModItems.STEEL_SWORD.get();
        }));
        this.setItemSlot(EquipmentSlot.OFFHAND, switch (captain.kit()) {
            case SWORD -> this.realmShield();
            case AXES -> new ItemStack(Items.IRON_AXE);
            default -> ItemStack.EMPTY;
        });
    }

    /** Der Hundemeister kommt nie allein. */
    private void bringHounds(ServerLevel level) {
        for (int i = 0; i < 2; i++) {
            RealmWarriorEntity hound = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.REALM_WARRIORS.get(WarriorRole.HOUND).get().create(level, EntitySpawnReason.REINFORCEMENT);
            if (hound != null && this.raid != null && this.raidGoal != null) {
                hound.setRealm(this.realm());
                hound.snapTo(this.getX() + (i == 0 ? 1.2 : -1.2), this.getY(), this.getZ() + 0.6, this.getYRot(), 0.0f);
                hound.finalizeSpawn(level, level.getCurrentDifficultyAt(this.blockPosition()), EntitySpawnReason.REINFORCEMENT, null);
                hound.joinRaid(this.raid, this.raidGoal);
                level.addFreshEntity(hound);
                io.github.sirschrolli.kingdomsatwar.war.RealmRaids.enlist(level, this.raid, hound);
            }
        }
    }

    /** (für Bilder in Fenstern und Vorführungen) Er sieht aus wie dieser Hauptmann. */
    public void showBadge(String badge) {
        this.entityData.set(DATA_CAPTAIN, badge);
    }

    /** Er ist fort und kommt später wieder: Dieses Lebewesen ist nicht mehr er. */
    public void forgetCaptain() {
        this.captain = null;
        this.mind = null;
    }

    /** Zeigt den Zuschauern eine Bewegung (siehe {@link #DATA_ACT}). */
    public void showAct(int act) {
        this.entityData.set(DATA_ACT, act);
    }

    /** Nummer der laufenden Bewegung (−1: keine) und ihr Beginn (nur zum Unterscheiden zweier gleicher). */
    public int actNumber() {
        return (this.entityData.get(DATA_ACT) & 0xFF) - 1;
    }

    public int actSequence() {
        return this.entityData.get(DATA_ACT) >> 8;
    }

    public float actTime(float partialTicks) {
        return this.tickCount - this.clientActStart + partialTicks;
    }

    private boolean flag(int bit) {
        return (this.entityData.get(DATA_FLAGS) & bit) != 0;
    }

    private void flag(int bit, boolean on) {
        byte now = this.entityData.get(DATA_FLAGS);
        byte then = (byte) (on ? now | bit : now & ~bit);
        if (then != now) {
            this.entityData.set(DATA_FLAGS, then);
        }
    }

    /** Steht er in Kampfstellung? */
    public boolean isAlert() {
        return this.flag(ALERT);
    }

    /** Im Sattel: die Lanze eingelegt. */
    public void setCharging(boolean charging) {
        this.flag(ALERT, charging);
    }

    public boolean isLoaded() {
        return this.flag(LOADED);
    }

    public void setLoaded(boolean loaded) {
        this.flag(LOADED, loaded);
    }

    public boolean isSneaking() {
        return this.flag(SNEAKS);
    }

    public void setSneaking(boolean sneaking) {
        this.flag(SNEAKS, sneaking);
    }

    /** Steht sein Setzschild im Feld? */
    public boolean hasPlanted() {
        return this.flag(PLANTED);
    }

    public void plantPavise(ServerLevel level, Vec3 at) {
        this.pavise = io.github.sirschrolli.kingdomsatwar.entity.realm.troop.PaviseEntity.plant(level, this, at).getUUID();
        this.flag(PLANTED, true);
    }

    /** Er nimmt seinen Setzschild wieder auf (wenn der noch steht). */
    public void takePavise(ServerLevel level) {
        if (this.pavise != null && level.getEntity(this.pavise) instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.troop.PaviseEntity shield) {
            shield.discard();
        }
        this.pavise = null;
        this.flag(PLANTED, false);
    }

    /** Auf Befehl: So lange (Ticks) schießt er mit brennenden Pfeilen. */
    public void lightArrows(long until) {
        this.fireArrows = until;
    }

    public boolean shootsFire() {
        return this.fireArrows > this.level().getGameTime();
    }

    /** Bleibt er zum Kämpfen, wo er steht (Schützen und Werfer auf der Mauer, dem Turm und dem Wagen, und wer in der Reihe steht)? */
    public boolean holdsGround() {
        return this.holdsPost() || this.aboard() || this.fighter != null && this.fighter.ordered();
    }

    /** Fährt er auf einem Streitwagen mit (er steht darauf, statt im Sattel zu sitzen)? */
    public boolean aboard() {
        return this.getVehicle() instanceof WarChariotEntity;
    }

    /** Lenkt er den Streitwagen (dann hält er die Zügel, statt zu kämpfen)? */
    public boolean drives() {
        return this.getVehicle() instanceof WarChariotEntity chariot && chariot.getFirstPassenger() == this;
    }

    /** Schützen und Werfer auf der Mauer und dem Turm verlassen ihren Posten nie. */
    public boolean holdsPost() {
        return this.post != null && this.role.ranged() && !this.role.mounted();
    }

    /** Für Tests: Er trifft nur, wer so nah bei ihm ist. */
    public void confine(double radius) {
        this.confine = radius;
    }

    public boolean mayReach(LivingEntity entity) {
        return entity.distanceToSqr(this.getX(), entity.getY(), this.getZ()) <= this.confine * this.confine;
    }

    /** Steht er mit dem anderen auf derselben Seite (dasselbe Reich, derselbe Heerhaufen, derselbe Herr)? */
    public boolean sidesWith(RealmWarriorEntity other) {
        return other.realm() == this.realm() || this.raid != null && this.raid.equals(other.raid) && !PATROL.equals(this.raid)
                || this.escortOf != null && this.escortOf.equals(other.escortOf);
    }

    /** Der Reiter ist aus dem Sattel: Er kämpft zu Fuß weiter – als Ritter oder als Bogenschütze, mit dem, was ihm an Kraft blieb. */
    public void dismounted(ServerLevel level) {
        WarriorRole afoot = this.role == WarriorRole.LANCER || this.role == WarriorRole.DRAGON_RIDER ? WarriorRole.KNIGHT : WarriorRole.ARCHER;
        RealmWarriorEntity man = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.REALM_WARRIORS.get(afoot).get().create(level, EntitySpawnReason.CONVERSION);
        if (man == null) {
            return;
        }
        man.setRealm(this.realm());
        man.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0f);
        man.populateDefaultEquipmentSlots(this.random, level.getCurrentDifficultyAt(this.blockPosition()));
        man.setLoaded(true);
        man.setHealth(Math.max(1.0f, man.getMaxHealth() * this.getHealth() / this.getMaxHealth()));
        man.castle = this.castle;
        if (this.post != null) {
            man.setPost(this.post, this.castle);
        }
        if (this.raid != null && this.raidGoal != null) {
            man.joinRaid(this.raid, this.raidGoal);
            man.patrolHome = this.patrolHome;
            man.patrolUntil = this.patrolUntil;
            man.quarry = this.quarry;
            io.github.sirschrolli.kingdomsatwar.war.RealmRaids.replaced(level, this, man);
        }
        if (this.escortOf != null) {
            man.startEscort(this.escortOf, this.escortUntil);
        }
        man.setPersistenceRequired();
        LivingEntity target = this.getTarget();
        this.discard();
        level.addFreshEntity(man);
        man.setTarget(target);
        if (man.fighter != null) {
            man.fighter.stagger(level);
        }
    }

    /** Führt er eine Bewegung aus, steht der Leib so, wie er es will – sonst drehte ihn Minecraft langsam seinem Kopf nach. */
    @Override
    protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) {
            @Override
            public void clientTick() {
                RealmWarriorEntity self = RealmWarriorEntity.this;
                if (self.actNumber() >= 0 && (!self.isPassenger() || self.aboard())) {
                    self.yBodyRot = self.getYRot();
                    self.yHeadRot = Mth.rotateIfNecessary(self.yHeadRot, self.yBodyRot, 65.0f);
                } else {
                    super.clientTick();
                }
            }
        };
    }

    /** Während einer Bewegung trägt ihn nur die Bewegung selbst (kein Schritt aus der Wegfindung dazwischen). */
    @Override
    public void travel(Vec3 input) {
        super.travel(this.fighter != null && this.fighter.rooted() && !this.isPassenger() ? Vec3.ZERO : input);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACT.equals(key)) {
            this.clientActStart = this.tickCount;
        }
    }

    /** Er fällt, bleibt liegen und verschwindet erst dann. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= FALL_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(RemovalReason.KILLED);
        }
    }

    // =====================================================================================
    // Daten
    // =====================================================================================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REALM, Realm.EISENMARK.id());
        builder.define(DATA_LIVERY, "");
        builder.define(DATA_VARIANT, (byte) 0);
        builder.define(DATA_ACT, 0);
        builder.define(DATA_FLAGS, (byte) LOADED);
        builder.define(DATA_CAPTAIN, "");
    }

    public Realm realm() {
        return Realm.byId(this.entityData.get(DATA_REALM));
    }

    /** Wessen Farben und Wappen er trägt: die seines Reichs – oder die des Herrn, dem es huldigt. */
    public Realm livery() {
        String id = this.entityData.get(DATA_LIVERY);
        return id.isEmpty() ? this.realm() : Realm.byId(id);
    }

    public void setLivery(Realm realm) {
        String id = realm.equals(this.realm()) ? "" : realm.id();
        if (!id.equals(this.entityData.get(DATA_LIVERY))) {
            this.entityData.set(DATA_LIVERY, id);
        }
    }

    public void setRealm(Realm realm) {
        this.entityData.set(DATA_REALM, realm.id());
        // wehrhafte Reiche: ein Viertel mehr Lebenskraft (bleibt beim Speichern erhalten)
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            boolean full = this.getHealth() >= this.getMaxHealth() - 0.01f;
            health.removeModifier(STALWART);
            if (realm.healthFactor() > 1.0) {
                health.addPermanentModifier(new AttributeModifier(STALWART, realm.healthFactor() - 1.0,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            if (full) {
                this.setHealth(this.getMaxHealth());
            }
        }
        // die Herrscher der kleineren Reiche lassen ihr Schwert nur manchmal fallen (es gibt viele von ihnen)
        if (this.role == WarriorRole.LORD) {
            this.setDropChance(EquipmentSlot.MAINHAND, realm.great() ? 1.0f : 0.25f);
        }
    }

    public int variant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, this.role.variants() - 1));
    }


    /** Posten (wo der Krieger steht) und Mitte seiner Burg. */
    public void setPost(BlockPos post, @Nullable BlockPos castle) {
        this.post = post.immutable();
        this.castle = castle == null ? null : castle.immutable();
        this.setHomeTo(post, (int) this.engageRadius() + 8);
    }

    public @Nullable BlockPos post() {
        return this.post;
    }

    public @Nullable BlockPos castle() {
        return this.castle;
    }

    /** Der Krieger zieht mit einem Heerhaufen gegen eine Siedlung (Ziel: das Stadtbanner); er hat dann keinen Posten. */
    public void joinRaid(java.util.UUID raid, BlockPos goal) {
        this.raid = raid;
        this.raidGoal = goal.immutable();
        this.post = null;
        this.castle = null;
        this.clearHome();
        // er findet seinen Weg auch über weite Strecken
        this.setBase(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** Neues Ziel des Heerhaufens (etwa beim Abzug der Sammelplatz). */
    public void setRaidGoal(BlockPos goal) {
        this.raidGoal = goal.immutable();
    }

    public java.util.@Nullable UUID raid() {
        return this.raid;
    }

    public @Nullable BlockPos raidGoal() {
        return this.raidGoal;
    }

    // =====================================================================================
    // Turmwache und Streife (seit 3.0.1)
    // =====================================================================================

    /** Die Streifen der Wachtürme ziehen unter dieser Kennung (sie gehören zu keinem Heerhaufen). */
    public static final java.util.UUID PATROL = new java.util.UUID(0x4B41_5700_0000_0001L, 0x5041_5452_4F4C_0001L);
    /** So weit sieht die Turmwache Feinde ihres Reichs. */
    public static final double WATCH_RANGE = 48.0;
    /** So lange (Ticks) bleibt es nach einem Alarm still: dann erst schickt der Turm die nächste Streife. */
    public static final long ALARM_COOLDOWN = 6000L;
    /** So lange (Ticks) jagt eine Streife; danach kehrt sie heim. */
    public static final long PATROL_TIME = 2400L;

    /** Macht den Krieger zur Turmwache des Turms mit der Glocke bei {@code bell}. */
    public void setWatch(BlockPos bell) {
        boolean first = this.watch == null;
        this.watch = bell.immutable();
        this.setBase(Attributes.FOLLOW_RANGE, WATCH_RANGE);
        if (first) {
            // die Turmwache schaut über die Brüstung: sie sieht, was vom Rand der Plattform aus zu sehen ist
            this.targetSelector.addGoal(2, new WatchTargetGoal<>(this, Player.class,
                    (target, level) -> this.watchEnemy(target) && this.watchSees(target) && !this.fooledBy(target)));
            this.targetSelector.addGoal(3, new WatchTargetGoal<>(this, SoldierEntity.class,
                    (target, level) -> this.watchEnemy(target) && this.watchSees(target)));
        }
    }

    /**
     * Wen die Turmwache entdeckt: wie {@link NearestAttackableTargetGoal}, nur ohne den Blick aus ihren eigenen Augen – der bliebe an
     * der Brüstung hängen (das Spiel prüft ihn auch dann, wenn das Ziel nicht zu sehen sein muss); ob sie den Feind sieht, entscheidet
     * {@link #watchSees}.
     */
    private static final class WatchTargetGoal<T extends LivingEntity> extends NearestAttackableTargetGoal<T> {
        WatchTargetGoal(RealmWarriorEntity watchman, Class<T> type, net.minecraft.world.entity.ai.targeting.TargetingConditions.Selector selector) {
            super(watchman, type, 10, false, false, selector);
            this.targetConditions.ignoreLineOfSight();
        }
    }

    /**
     * Sieht die Turmwache den Feind? Sie lehnt sich über die Brüstung: Gerechnet wird in Augenhöhe vom Rand der Plattform in seiner
     * Richtung (gut vier Blöcke von der Mitte des Turms) – Pfosten, Brüstung und Dach des eigenen Turms verdecken nichts.
     */
    private boolean watchSees(LivingEntity target) {
        BlockPos tower = this.castle;
        if (tower == null) {
            return this.getSensing().hasLineOfSight(target);
        }
        double dx = target.getX() - (tower.getX() + 0.5);
        double dz = target.getZ() - (tower.getZ() + 0.5);
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 5.0) {
            return this.getSensing().hasLineOfSight(target);
        }
        Vec3 from = new Vec3(tower.getX() + 0.5 + dx / length * 4.6, this.getEyeY(), tower.getZ() + 0.5 + dz / length * 4.6);
        Vec3 to = target.getEyePosition();
        return this.level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    public @Nullable BlockPos watch() {
        return this.watch;
    }

    /** Wann die Turmwache zuletzt Alarm geschlagen hat (Spielzeit). */
    public long alarmAt() {
        return this.alarmAt;
    }

    /** Der Krieger geht mit der Streife eines Wachturms: Er jagt {@code quarry} bis {@code until} und kehrt dann zu {@code home} zurück. */
    public void joinPatrol(BlockPos home, LivingEntity quarry, long until) {
        this.joinRaid(PATROL, quarry.blockPosition());
        this.patrolHome = home.immutable();
        this.quarry = quarry.getUUID();
        this.patrolUntil = until;
    }

    /** Gehört der Krieger zur Streife eines Wachturms? */
    public boolean onPatrol() {
        return this.patrolHome != null;
    }

    /** Der Krieg ist vorbei: Er zieht zu {@code home} ab und verschwindet dort (seit 2.0). Wer ihn unterwegs angreift, bekommt es noch mit ihm zu tun. */
    public void goHome(BlockPos home) {
        this.spying = false;
        this.raid = PATROL;
        this.raidGoal = home.immutable();
        this.patrolHome = home.immutable();
        this.quarry = null;
        this.patrolUntil = this.level().getGameTime();
        this.setTarget(null);
        if (this.fighter != null) {
            this.fighter.order(null);
        }
    }

    /** Ein Kundschafter: Er schaut sich um und geht jedem Kampf aus dem Weg, solange ihn niemand angreift (seit 2.0). */
    public void spy(boolean spying) {
        this.spying = spying;
    }

    public boolean isSpying() {
        return this.spying;
    }

    /**
     * Die Turmwache hat einen Feind ihres Reichs gesehen: Sie läutet die Glocke des Turms, und – wenn der letzte Alarm lange genug
     * her ist – zieht eine Streife aus, die ihn jagt.
     */
    private void towerAlarm(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level) || this.watch == null) {
            return;
        }
        long now = level.getGameTime();
        if (now - this.alarmAt < ALARM_COOLDOWN) {
            return;
        }
        this.alarmAt = now;
        net.minecraft.world.level.block.state.BlockState bell = level.getBlockState(this.watch);
        if (bell.getBlock() instanceof net.minecraft.world.level.block.BellBlock block) {
            block.attemptToRing(this, level, this.watch, null);
        }
        level.playSound(null, this.watch, SoundEvents.BELL_BLOCK, this.getSoundSource(), 3.0f, 0.75f);
        Realm realm = this.realm();
        Component message = Component.translatable("realm.kingdomsatwar.tower.alarm", realm.shortName()).withStyle(net.minecraft.ChatFormatting.RED);
        java.util.UUID owner = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.ownerOf(target);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) < 80.0 * 80.0 && (player == target || player.getUUID().equals(owner))) {
                player.sendSystemMessage(message);
                io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/watchtower");
            }
        }
        int spawned = io.github.sirschrolli.kingdomsatwar.war.RealmTowers.sendPatrol(level, this, target);
        io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("Turmwache von {} schlägt Alarm ({} Krieger auf Streife)", realm.id(), spawned);
    }

    /** Jede Sekunde: die Streife jagt, kehrt nach ihrer Zeit heim und verschwindet am Turm; die Turmwache prüft ihr Reich. */
    private void watchTick(ServerLevel level) {
        if (this.watch != null && !this.watchChecked && this.castle != null) {
            this.watchChecked = true;
            // in alten Welten kann das Land an der Grenze einem anderen Reich gehören als bei der Entstehung des Turms
            Realm owner = io.github.sirschrolli.kingdomsatwar.war.RealmMap.owner(level, this.castle);
            if (owner != this.realm()) {
                this.setRealm(owner);
            }
        }
        if (this.patrolHome == null) {
            return;
        }
        long now = level.getGameTime();
        if (now < this.patrolUntil) {
            // der Gejagte: wo er zuletzt war, dahin zieht die Streife
            if (this.quarry != null && this.getTarget() == null && level.getEntity(this.quarry) instanceof LivingEntity hunted
                    && hunted.isAlive() && hunted.distanceToSqr(this) < 64.0 * 64.0
                    && !(hunted instanceof Player player && io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), player))) {
                this.setRaidGoal(hunted.blockPosition());
            }
            return;
        }
        // die Zeit ist um: heim zum Turm; wer dort ist (oder zu lange unterwegs), verschwindet
        if (!this.patrolHome.equals(this.raidGoal)) {
            this.setRaidGoal(this.patrolHome);
            if (this.getTarget() != null && this.getTarget().distanceToSqr(this) > 12.0 * 12.0) {
                this.setTarget(null);
            }
        }
        if (this.blockPosition().closerThan(this.patrolHome, 4.0) || now > this.patrolUntil + PATROL_TIME) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Era", this.fromBefore ? 0 : ERA);
        output.putString("Realm", this.realm().id());
        output.putInt("Variant", this.variant());
        output.storeNullable("Pavise", net.minecraft.core.UUIDUtil.CODEC, this.pavise);
        output.storeNullable("Captain", net.minecraft.core.UUIDUtil.CODEC, this.captain);
        if (this.enlisted) {
            output.putBoolean("Enlisted", true);
        }
        if (this.post != null) {
            output.putInt("PostX", this.post.getX());
            output.putInt("PostY", this.post.getY());
            output.putInt("PostZ", this.post.getZ());
        }
        if (this.castle != null) {
            output.putInt("CastleX", this.castle.getX());
            output.putInt("CastleY", this.castle.getY());
            output.putInt("CastleZ", this.castle.getZ());
        }

        if (this.raid != null && this.raidGoal != null) {
            output.store("Raid", net.minecraft.core.UUIDUtil.CODEC, this.raid);
            output.store("RaidGoal", BlockPos.CODEC, this.raidGoal);
        }
        if (this.watch != null) {
            output.store("Watch", BlockPos.CODEC, this.watch);
            output.putLong("AlarmAt", this.alarmAt);
        }
        if (this.patrolHome != null) {
            output.store("PatrolHome", BlockPos.CODEC, this.patrolHome);
            output.putLong("PatrolUntil", this.patrolUntil);
            output.storeNullable("Quarry", net.minecraft.core.UUIDUtil.CODEC, this.quarry);
        }
        if (this.escortOf != null) {
            output.store("EscortOf", net.minecraft.core.UUIDUtil.CODEC, this.escortOf);
            output.putLong("EscortUntil", this.escortUntil);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (input.getIntOr("Era", 0) < ERA) {
            this.refit();
        }
        this.setRealm(Realm.byId(input.getStringOr("Realm", Realm.EISENMARK.id())));
        this.setVariant(input.getIntOr("Variant", 0));
        this.pavise = input.read("Pavise", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        this.flag(PLANTED, this.pavise != null);
        this.castle = input.getInt("CastleX").isPresent()
                ? new BlockPos(input.getIntOr("CastleX", 0), input.getIntOr("CastleY", 0), input.getIntOr("CastleZ", 0)) : null;
        if (input.getInt("PostX").isPresent()) {
            this.setPost(new BlockPos(input.getIntOr("PostX", 0), input.getIntOr("PostY", 0), input.getIntOr("PostZ", 0)), this.castle);
        }

        java.util.UUID raidId = input.read("Raid", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        BlockPos goal = input.read("RaidGoal", BlockPos.CODEC).orElse(null);
        if (raidId != null && goal != null) {
            this.joinRaid(raidId, goal);
        }
        this.enlisted = input.getBooleanOr("Enlisted", false);
        java.util.UUID captainId = input.read("Captain", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        if (captainId != null && this.level() instanceof ServerLevel level) {
            io.github.sirschrolli.kingdomsatwar.war.captain.Captain known = io.github.sirschrolli.kingdomsatwar.war.captain.Captains.byId(level, captainId);
            // (nur wenn das Verzeichnis ihn noch für diesen hier hält: Sonst gäbe es ihn nach einem Absturz zweimal)
            if (known != null && known.isBorneBy(this.getUUID())) {
                float health = this.getHealth();
                this.captain = captainId;
                this.lead(level, known);
                this.setHealth(Math.min(health, this.getMaxHealth()));
            } else {
                this.enlisted = false;
            }
        }
        input.read("Watch", BlockPos.CODEC).ifPresent(this::setWatch);
        this.alarmAt = input.getLongOr("AlarmAt", Long.MIN_VALUE / 2);
        this.patrolHome = input.read("PatrolHome", BlockPos.CODEC).orElse(null);
        this.patrolUntil = input.getLongOr("PatrolUntil", 0L);
        this.quarry = input.read("Quarry", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        long escortUntil = input.getLongOr("EscortUntil", 0L);
        input.read("EscortOf", net.minecraft.core.UUIDUtil.CODEC).ifPresent(id -> this.startEscort(id, escortUntil));
    }

    // =====================================================================================
    // Namen
    // =====================================================================================

    @Override
    protected Component getTypeName() {
        if (this.role == WarriorRole.LORD) {
            return this.rulerName();
        }
        io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge badge = this.badge();
        if (badge != null) {
            return badge.fullName();
        }
        return Component.translatable("entity.kingdomsatwar.realm_warrior.of", super.getTypeName(), this.realm().shortName());
    }

    /** Name des Herrschers (seit 2.0 kann es auch ein Erbe sein). */
    public Component rulerName() {
        return this.realm().ruler();
    }


    // =====================================================================================
    // Wer ist Feind?
    // =====================================================================================

    /** Wie weit sich der Krieger vom Posten löst, um zu kämpfen. */
    private double engageRadius() {
        return this.role == WarriorRole.KNIGHT || this.role == WarriorRole.LORD || this.role == WarriorRole.GUARD ? 14.0 : this.holdsPost() ? 4.0 : 40.0;
    }

    /**
     * Wer in die Burg eindringt (oder mit dem Reich im Krieg liegt), ist Feind – außer er trägt die Farben des Reichs (seit 3.7.7, siehe
     * {@link io.github.sirschrolli.kingdomsatwar.war.Disguise}): dann hält ihn der Krieger für einen der Ihren.
     */
    public boolean isIntruder(LivingEntity target) {
        return this.intruder(target) && !this.fooledBy(target);
    }

    /** Hält ihn der Krieger in den Farben seines Reichs für einen der Ihren? (Fragt erst, wenn er ihn sonst angriffe.) */
    private boolean fooledBy(LivingEntity target) {
        if (target instanceof ServerPlayer player && this.level() instanceof ServerLevel level
                && io.github.sirschrolli.kingdomsatwar.war.Disguise.fools(level, this.realm(), player)) {
            io.github.sirschrolli.kingdomsatwar.war.Disguise.fooled(level, player, this.realm());
            return true;
        }
        return false;
    }

    private boolean intruder(LivingEntity target) {
        if (target instanceof RealmWarriorEntity || !target.isAlive() || this.yielded > 0 || this.escortOf != null || this.spying) {
            return false;
        }
        // seit Teil 10: In der Feldschlacht zählt nur, auf wessen Seite jemand kämpft; wer bloß zusieht, den lassen sie in Ruhe
        if (io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.isCamp(this.raid)) {
            return this.level() instanceof ServerLevel field && this.distanceToSqr(target) < 30.0 * 30.0 && !(target instanceof Player player && (player.isCreative() || player.isSpectator()))
                    && io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.hates(field, this.raid, target)
                    && (this.role.ranged() || !(target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity dragon && dragon.isFlying()));
        }
        // seit 2.0: Kniet ihr Herrscher, ruhen die Waffen, bis das Urteil gesprochen ist
        if (this.level() instanceof ServerLevel hushed && RealmState.of(hushed).hushed(this.realm(), hushed.getGameTime())) {
            return false;
        }
        // seit 3.0.2: wer unter der weißen Fahne kommt oder einen Vertrag mit dem Reich hat, ist willkommen
        if (target instanceof Player player && this.level() instanceof ServerLevel level
                && io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), player)) {
            return false;
        }
        if (this.raid != null) {
            return this.raidEnemy(target);
        }
        if (this.watch != null) {
            return this.watchEnemy(target);
        }
        if (this.castle == null) {
            return this.distanceToSqr(target) < 16.0 * 16.0;
        }
        double dx = target.getX() - (this.castle.getX() + 0.5);
        double dz = target.getZ() - (this.castle.getZ() + 0.5);
        double dy = target.getY() - this.castle.getY();
        boolean inside = Math.abs(dx) < CASTLE_RADIUS && Math.abs(dz) < CASTLE_RADIUS && dy > -12 && dy < 48;
        if (this.level() instanceof ServerLevel level
                && (target instanceof Player || target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity)) {
            RealmState state = RealmState.of(level);
            if (state.isConquered(this.realm())) {
                return false;
            }
            java.util.UUID owner = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.ownerOf(target);
            if (owner != null && state.atWar(this.realm(), owner) && dx * dx + dz * dz < 64.0 * 64.0) {
                // Drachen in der Luft erreichen nur die Schützen
                return !(target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity dragon && dragon.isFlying())
                        || this.role.ranged();
            }
        }
        if (!inside) {
            return false;
        }
        // Ritter und Herrscher greifen nur an, wer in den Thronsaal kommt; Schützen, wen sie treffen können
        return this.role.ranged() ? this.distanceToSqr(target) < 26.0 * 26.0
                : this.post == null || target.distanceToSqr(Vec3.atCenterOf(this.post)) < Math.pow(this.engageRadius() + 4.0, 2);
    }

    /**
     * Feinde eines Heerhaufens: Spieler, die mit dem Reich im Krieg liegen, und deren Soldaten – in Sichtweite. Bürger
     * lassen sie in Ruhe (geplündert wird das Lager).
     */
    private boolean raidEnemy(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level) || this.distanceToSqr(target) > 28.0 * 28.0) {
            return false;
        }
        RealmState state = RealmState.of(level);
        // seit 2.0: Geliehene Leute kämpfen gegen den, gegen den der Heerhaufen zieht, auch wenn ihr eigenes Reich nicht im Krieg mit ihm liegt
        java.util.UUID against = this.raid == null ? null : io.github.sirschrolli.kingdomsatwar.war.WarPlans.quarry(level, this.raid);
        if (target instanceof Player player) {
            return !player.isCreative() && !player.isSpectator() && (state.atWar(this.realm(), player.getUUID()) || player.getUUID().equals(against))
                    && !io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), player);
        }
        if (target instanceof SoldierEntity || target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity) {
            java.util.UUID owner = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.ownerOf(target);
            boolean airborne = target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity dragon && dragon.isFlying();
            return owner != null && (state.atWar(this.realm(), owner) || owner.equals(against)) && (!airborne || this.role.ranged());
        }
        return false;
    }

    /**
     * Feinde der Turmwache: wer mit ihrem Reich im Krieg liegt (Spieler, ihre Soldaten und Drachen) und in Sichtweite ist – wer in
     * Frieden vorbeizieht, den lässt sie ziehen; ist ihr Reich erobert, hält sie nach niemandem mehr Ausschau.
     */
    private boolean watchEnemy(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level)) {
            return false;
        }
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        if (dx * dx + dz * dz > WATCH_RANGE * WATCH_RANGE) {
            return false;
        }
        RealmState state = RealmState.of(level);
        if (state.isConquered(this.realm())) {
            return false;
        }
        if (target instanceof Player player) {
            return !player.isCreative() && !player.isSpectator() && state.atWar(this.realm(), player.getUUID());
        }
        java.util.UUID owner = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.ownerOf(target);
        return (target instanceof SoldierEntity || target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity)
                && owner != null && state.atWar(this.realm(), owner);
    }

    private boolean near(LivingEntity target, double radius) {
        BlockPos home = this.post != null ? this.post : this.blockPosition();
        return target.distanceToSqr(Vec3.atCenterOf(home)) < radius * radius;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        if (other instanceof RealmWarriorEntity warrior) {
            return warrior.realm() == this.realm();
        }
        // seit 3.0.2: die Waffenhilfe steht zu dem, dem sie folgt, und zu seinen Soldaten
        if (this.escortOf != null && (this.escortOf.equals(other.getUUID())
                || other instanceof SoldierEntity soldier && this.escortOf.equals(soldier.getOwnerId()))) {
            return true;
        }
        return super.considersEntityAsAlly(other);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = this.getTarget();
        super.setTarget(target);
        // nur wenn der Gegner wirklich Ziel wurde (Kreative und Unverwundbare lehnt das Spiel ab – sonst riefen sich die Krieger
        // gegenseitig ohne Ende zu Hilfe)
        LivingEntity now = this.getTarget();
        if (before == null && now != null && (now instanceof Player || now instanceof SoldierEntity)) {
            this.raiseAlarm(now);
        }
    }

    /** Alarm: die Krieger in der Nähe greifen denselben Eindringling an, die Glocke der Burg läutet. */
    private void raiseAlarm(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.watch != null) {
            this.towerAlarm(target);
            return;
        }
        AABB box = this.getBoundingBox().inflate(24.0, 10.0, 24.0);
        for (RealmWarriorEntity other : level.getEntitiesOfClass(RealmWarriorEntity.class, box,
                w -> w != this && w.realm() == this.realm() && w.getTarget() == null && w.isIntruder(target))) {
            other.setTarget(target);
        }
        if (this.castle != null && target instanceof ServerPlayer player
                && RealmState.of(level).alarm(this.realm(), level.getGameTime())) {
            level.playSound(null, this.castle.above(8), SoundEvents.BELL_BLOCK, this.getSoundSource(), 3.0f, 0.8f);
            player.sendSystemMessage(Component.translatable("realm.kingdomsatwar.alarm", this.realm().shortName()), true);
        }
    }

    // =====================================================================================
    // Laufen, Kämpfen, Schild
    // =====================================================================================

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.tickCount % 40 == 5 && !io.github.sirschrolli.kingdomsatwar.war.fall.Successions.convert(level, this)) {
            return;                                                                            // (sein Reich gibt es nicht mehr)
        }
        if (this.yielded > 0) {
            // er kniet (zum Spieler hin, dem er sich ergeben hat), bis er abzieht
            this.setTarget(null);
            this.navigation.stop();
            if (this.fighter != null) {
                if (!this.fighter.plays("kniet_nieder") && !this.fighter.plays("kniet")) {
                    this.fighter.perform("kniet", 0);
                }
                this.fighter.tick(level);
            }
            this.setYRot(this.yieldYaw);
            this.setYBodyRot(this.yieldYaw);
            this.setYHeadRot(this.yieldYaw);
            if (this.captain != null && this.yielded == 2) {
                this.giveParole(level);                                                      // (keine Entscheidung ist auch eine)
            }
            if (--this.yielded <= 0) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.6, 0.3,
                        0.02);
                this.discard();
            }
            return;
        }
        if (this.fromBefore) {
            this.fromBefore = false;
            if (Muster.renew(level, this)) {
                return;
            }
        }
        // seit Teil 10: Wer eine Burg bewacht oder ein Heer führt, ist kein Namenloser
        if (!this.enlisted && this.role == WarriorRole.CAPTAIN && this.tickCount > 5 && (this.raid != null && !PATROL.equals(this.raid) || this.castle != null) && this.escortOf == null
                && !this.hasCustomName()) {
            this.enlisted = true;
            io.github.sirschrolli.kingdomsatwar.war.captain.Captains.enlist(level, this);
        }
        if (this.mind != null) {
            this.mind.tick(level);
            if (this.isRemoved()) {
                return;
            }
            if (this.getTarget() != null && this.mind != null && this.mind.overlooks(level, this.getTarget())) {
                this.setTarget(null);
            }
        }
        this.courage.tick(level);
        if (this.isRemoved()) {
            return;
        }
        if (this.escortOf != null && this.tickCount % 20 == 7) {
            this.escortTick(level);
        }
        if (this.tickCount % 100 == 2) {
            this.setLivery(io.github.sirschrolli.kingdomsatwar.war.feud.Vassals.livery(level, this));
        }
        // seit 3.0.2: wer willkommen ist (weiße Fahne, Vertrag), den lassen sie wieder in Ruhe
        if (this.tickCount % 10 == 3 && this.getTarget() instanceof Player wanted && !io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.isCamp(this.raid)
                && io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), wanted)) {
            this.setTarget(null);
        }
        if (this.getTarget() != null && this.tickCount % 5 == 1 && RealmState.of(level).hushed(this.realm(), level.getGameTime())) {
            this.setTarget(null);
        }
        LivingEntity target = this.getTarget();
        // nicht über die Burg hinaus verfolgen
        if (target != null && this.castle != null) {
            double dx = target.getX() - this.castle.getX();
            double dz = target.getZ() - this.castle.getZ();
            boolean warTarget = target instanceof Player player && RealmState.of(level).atWar(this.realm(), player.getUUID());
            double leash = warTarget ? LEASH + 20.0 : LEASH;
            if (dx * dx + dz * dz > leash * leash || this.post != null && !this.role.ranged()
                    && this.distanceToSqr(Vec3.atCenterOf(this.post)) > Math.pow(this.engageRadius() + 16.0, 2)) {
                this.setTarget(null);
            }
        }
        if (this.fighter != null) {
            this.fighter.tick(level);
            if (!this.role.mounted()) {
                this.flag(ALERT, this.getTarget() != null);
            } else if (this.getTarget() == null) {
                this.flag(ALERT, false);
            }
            if (this.getTarget() == null && this.isSneaking()) {
                this.setSneaking(false);
            }
        }
        if (this.role == WarriorRole.LORD) {
            this.lordTick(level);
        }
        if ((this.watch != null || this.patrolHome != null) && this.tickCount % 20 == 0) {
            this.watchTick(level);
        }
        // seit 1.1: Sein Heerhaufen ist längst vorbei (die Gegend war beim Abzug nicht geladen) – dann zieht auch er ab. Vorher kämpfte er
        // für immer weiter, ohne Leiste und ohne Beute, und jeder Haufen, vor dem jemand floh, ließ seine Krieger in der Siedlung zurück
        if (this.raid != null && !PATROL.equals(this.raid) && this.tickCount % 20 == 10
                && !io.github.sirschrolli.kingdomsatwar.war.RealmRaids.underway(level, this.raid)) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
            this.discard();
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        // seit 3.0.4: Saboteure haben die Waffenkammer verdorben – stumpfe Klingen, morsche Schäfte
        float weakness = io.github.sirschrolli.kingdomsatwar.war.Reign.sabotage(level, this.realm());
        net.minecraft.world.entity.ai.attributes.AttributeInstance damage =
                this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        if (weakness < 1.0f && damage != null) {
            damage.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SABOTAGED, weakness - 1.0f,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        try {
            return super.doHurtTarget(level, target);
        } finally {
            if (damage != null) {
                damage.removeModifier(SABOTAGED);
            }
        }
    }

    /** Für einen Schlag: die verdorbene Waffenkammer (seit 3.0.4). */
    private static final net.minecraft.resources.Identifier SABOTAGED = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("sabotaged");

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.yielded > 0) {
            return false;   // wer sich ergeben hat, wird geschont
        }
        if (this.escortOf != null && source.getEntity() != null && (this.escortOf.equals(source.getEntity().getUUID())
                || source.getEntity() instanceof SoldierEntity soldier && this.escortOf.equals(soldier.getOwnerId()))) {
            return false;   // die Waffenhilfe nimmt dem, dem sie folgt (und seinen Leuten), keinen Streich übel
        }
        // seit Teil 10: In der Feldschlacht entscheidet der erste Hieb, auf wessen Seite man steht; die eigenen Leute trifft man nicht
        boolean battle = io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.isCamp(this.raid);
        if (battle && source.getEntity() != null && !io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.strikes(level, this, source.getEntity())) {
            return false;
        }
        if (!battle && source.getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()
                && !RealmState.of(level).isConquered(this.realm())) {
            if (io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.truce(level, this.realm(), player.getUUID())) {
                // Teil 10: Über ihrer Burg weht die weiße Fahne, und er schlägt trotzdem zu
                io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.struck(level, this, player.getUUID());
            } else if (io.github.sirschrolli.kingdomsatwar.war.Diplomacy.whiteFlag(player)) {
                // Verrat unter der weißen Fahne
                io.github.sirschrolli.kingdomsatwar.war.Diplomacy.treachery(level, player, this.realm());
            } else if (io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), player)) {
                // wer mit einem Vertrag einen Krieger des Reichs angreift, bricht ihn
                io.github.sirschrolli.kingdomsatwar.war.Diplomacy.war(level, this.realm(), player.getUUID());
            }
        }
        if (this.fighter == null) {
            return super.hurtServer(level, source, amount);
        }
        // seit 2.0: Er fängt Schläge ab, und wer taumelt, den trifft es härter
        if (this.isAlive() && this.fighter.defends(level, source, amount)) {
            if (source.getEntity() instanceof ServerPlayer player) {
                io.github.sirschrolli.kingdomsatwar.war.Disguise.struck(player, this);
            }
            return false;
        }
        if (this.mind != null) {
            amount = this.mind.harm(level, source, amount);
        }
        boolean hurt = super.hurtServer(level, source, amount * this.fighter.exposed());
        if (hurt && this.isAlive()) {
            this.spying = false;                                                             // ertappt: Jetzt wehrt er sich (oder ruft Hilfe)
            this.fighter.wounded(level, source, amount);
            this.courage.wounded(level, amount, source.getEntity());
            if (this.mind != null) {
                this.mind.hurt(level, source);
            }
        }
        return hurt;
    }

    // =====================================================================================
    // Verhandeln (seit 3.0.2): sich ergeben, Waffenhilfe, Verbündete schützen
    // =====================================================================================

    /** Ritter und Hauptleute ergeben sich manchmal, statt zu fallen – wenn ein Spieler sie besiegt. */
    private boolean yieldsTo(ServerLevel level, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || player.isSpectator() || this.escortOf != null) {
            return false;
        }
        float chance = this.role == WarriorRole.KNIGHT ? io.github.sirschrolli.kingdomsatwar.war.Diplomacy.KNIGHT_YIELDS
                : this.role == WarriorRole.CAPTAIN ? this.captain != null ? NAMED_YIELDS : io.github.sirschrolli.kingdomsatwar.war.Diplomacy.CAPTAIN_YIELDS : 0.0f;
        // seit 3.0.4: gehen Gerüchte über die Schwäche des Herrschers um (Spione des Spielers), ergeben sie sich doppelt so oft
        if (io.github.sirschrolli.kingdomsatwar.war.Reign.rumoured(level, this.realm(), player.getUUID())) {
            chance *= 2.0f;
        }
        if (chance <= 0.0f || this.random.nextFloat() >= chance) {
            return false;
        }
        this.yieldTo(level, player);
        return true;
    }

    /**
     * Der Krieger ergibt sich dem Spieler: Er kniet nieder, legt die Waffe ab und gibt sein Ehrenwort (der Spieler bekommt es), dann
     * zieht er ab. Für sein Reich ist er verloren wie ein Gefallener, und es liegt mit dem Spieler im Krieg.
     */
    public void yieldTo(ServerLevel level, ServerPlayer player) {
        this.setHealth(Math.max(2.0f, this.getHealth()));
        // (Teil 10: Ein Hauptmann mit Namen kniet länger – der Sieger entscheidet, was aus ihm wird)
        this.yielded = this.captain != null ? KNEELS : 60;
        this.victor = player.getUUID();
        this.setPanicking(false);
        this.setTarget(null);
        this.navigation.stop();
        // er legt Waffe und Schild ab (beides bleibt beim Reich – keine Beute)
        if (this.isUsingItem()) {
            this.stopUsingItem();
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        // auf ein Knie, das Gesicht zum Sieger
        this.yieldYaw = (float) (Mth.atan2(player.getZ() - this.getZ(), player.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0f;
        this.setYRot(this.yieldYaw);
        this.setYBodyRot(this.yieldYaw);
        this.setYHeadRot(this.yieldYaw);
        if (this.fighter != null) {
            this.fighter.perform("kniet_nieder", 1);
        }
        io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge badge = this.badge();
        if (this.captain != null && badge != null) {
            player.sendSystemMessage(Component.translatable("captain.kingdomsatwar.kneels", badge.fullName().withStyle(net.minecraft.ChatFormatting.WHITE)).withStyle(net.minecraft.ChatFormatting.GOLD));
            io.github.sirschrolli.kingdomsatwar.war.Courage.rout(level, this, 26.0);
        } else {
            this.parole(player, io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierNames.random(this.random, false));
        }
        level.playSound(null, this.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), this.getSoundSource(), 1.0f, 0.7f);
        RealmState state = RealmState.of(level);
        if (this.raid == null && this.watch == null) {
            state.warriorFallen(this.realm());
        }
        state.save(level);
        // auch sein Heerhaufen zählt ihn zu den Verlorenen (sonst bliebe der Haufen ungeschlagen, wenn sich sein Hauptmann ergibt)
        io.github.sirschrolli.kingdomsatwar.war.RealmRaids.yielded(level, this);
        io.github.sirschrolli.kingdomsatwar.war.Diplomacy.war(level, this.realm(), player.getUUID());
    }

    /** So oft ergibt sich ein Hauptmann mit Namen, statt zu fallen, und so lange (Ticks) wartet er auf die Entscheidung. */
    private static final float NAMED_YIELDS = 0.45f;
    private static final int KNEELS = 500;
    /** Wem er sich ergeben hat. */
    private java.util.@Nullable UUID victor;

    public java.util.@Nullable UUID victor() {
        return this.victor;
    }

    /** Er gibt sein Ehrenwort: ein Brief, den man bei seinem Reich gegen einen Gefangenen eintauscht. */
    private void parole(ServerPlayer player, String name) {
        ItemStack parole = io.github.sirschrolli.kingdomsatwar.item.ParoleItem.of(this.realm(), this.role, name);
        Component who = Component.translatable("diplomacy.kingdomsatwar.rank." + this.role.id()).append(" " + name);
        player.getInventory().placeItemBackInInventory(parole, net.minecraft.util.Prediction.SERVER_ONLY);
        player.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.yields", who, this.realm().displayName())
                .withStyle(net.minecraft.ChatFormatting.GOLD));
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/parole");
    }

    /** Der Sieger nimmt sein Ehrenwort (oder hat sich nicht entschieden): Er zieht ab und ist in ein paar Tagen wieder auf seiner Burg. */
    public void giveParole(ServerLevel level) {
        io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge badge = this.badge();
        if (this.victor != null && badge != null && level.getPlayerByUUID(this.victor) instanceof ServerPlayer player) {
            this.parole(player, badge.name());
        }
        if (this.captain != null) {
            io.github.sirschrolli.kingdomsatwar.war.captain.Captains.paroled(level, this.captain);
            this.forgetCaptain();
        }
        this.yielded = Math.min(this.yielded, 1);
    }

    @Override
    protected InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        if (this.yielded > 0 && this.badge() != null && hand == net.minecraft.world.InteractionHand.MAIN_HAND) {
            if (player instanceof ServerPlayer lord) {
                io.github.sirschrolli.kingdomsatwar.war.captain.CaptainDeals.open(lord, this);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    /** Wer siegt, steigt auf (Teil 10). */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim, DamageSource source) {
        if (this.captain != null && victim instanceof ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.war.captain.Captains.triumph(level, this.captain, player);
        }
        return super.killedEntity(level, victim, source);
    }

    /** Zieht sein Trupp heim, sitzt er wieder auf seiner Burg. */
    @Override
    public void remove(RemovalReason reason) {
        if (this.captain != null && reason == RemovalReason.DISCARDED && this.level() instanceof ServerLevel level) {
            io.github.sirschrolli.kingdomsatwar.war.captain.Captains.release(level, this.captain);
            this.captain = null;
        }
        super.remove(reason);
    }

    /** Hat sich ergeben und kniet noch? */
    public boolean hasYielded() {
        return this.yielded > 0;
    }


    /** Waffenhilfe: Der Krieger folgt {@code player} bis {@code until} (Spielzeit) und kämpft für ihn. */
    public void escort(ServerPlayer player, long until) {
        this.startEscort(player.getUUID(), until);
    }

    private void startEscort(java.util.UUID player, long until) {
        boolean first = this.escortOf == null;
        this.escortOf = player;
        this.escortUntil = until;
        this.setBase(Attributes.FOLLOW_RANGE, 32.0);
        if (first) {
            this.goalSelector.addGoal(4, new FollowEscortGoal());
            this.targetSelector.addGoal(1, new DefendEscortGoal());
        }
    }

    /** Wem die Waffenhilfe folgt ({@code null}: niemandem). */
    public java.util.@Nullable UUID escortOf() {
        return this.escortOf;
    }

    /** Wer einen Verbündeten des Reichs angreift (in der Nähe), den greifen die Krieger an. */
    private boolean defendsAlly(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel level) || !(target instanceof net.minecraft.world.entity.Mob mob) || this.yielded > 0
                || target instanceof RealmWarriorEntity warrior && warrior.realm() == this.realm()) {
            return false;
        }
        if (!(mob.getTarget() instanceof ServerPlayer player) || mob.distanceToSqr(player) > 16.0 * 16.0 || this.distanceToSqr(mob) > 24.0 * 24.0) {
            return false;
        }
        return io.github.sirschrolli.kingdomsatwar.war.Diplomacy.allied(level, this.realm(), player.getUUID());
    }

    /** Jede Sekunde: Die Waffenhilfe zieht heim, wenn ihre Zeit um ist. */
    private void escortTick(ServerLevel level) {
        if (this.escortOf == null || level.getGameTime() < this.escortUntil) {
            return;
        }
        if (level.getEntity(this.escortOf) instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.aid_leaves", this.realm().shortName()), true);
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
        this.discard();
    }

    /** Die Waffenhilfe bleibt in der Nähe dessen, dem sie folgt (fällt er zu weit zurück, holt sie ihn ein). */
    private final class FollowEscortGoal extends Goal {
        private int repath;

        FollowEscortGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private @Nullable Player lord() {
            java.util.UUID id = RealmWarriorEntity.this.escortOf;
            return id == null ? null : RealmWarriorEntity.this.level().getPlayerByUUID(id);
        }

        @Override
        public boolean canUse() {
            Player lord = this.lord();
            return lord != null && !lord.isSpectator() && RealmWarriorEntity.this.getTarget() == null
                    && RealmWarriorEntity.this.distanceToSqr(lord) > 5.0 * 5.0;
        }

        @Override
        public boolean canContinueToUse() {
            Player lord = this.lord();
            return lord != null && RealmWarriorEntity.this.getTarget() == null && RealmWarriorEntity.this.distanceToSqr(lord) > 3.0 * 3.0;
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void stop() {
            RealmWarriorEntity.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            Player lord = this.lord();
            if (lord == null || --this.repath > 0) {
                return;
            }
            this.repath = 10;
            if (RealmWarriorEntity.this.distanceToSqr(lord) > 28.0 * 28.0) {
                // zu weit: zu ihm hin (wie ein Tier, das seinem Herrn folgt)
                for (int i = 0; i < 10; i++) {
                    int x = lord.getBlockX() + RealmWarriorEntity.this.random.nextInt(7) - 3;
                    int z = lord.getBlockZ() + RealmWarriorEntity.this.random.nextInt(7) - 3;
                    BlockPos spot = new BlockPos(x, lord.getBlockY(), z);
                    var level = RealmWarriorEntity.this.level();
                    if (Math.abs(x - lord.getBlockX()) + Math.abs(z - lord.getBlockZ()) >= 2 && level.getBlockState(spot.below()).isSolid()
                            && level.getBlockState(spot).getCollisionShape(level, spot).isEmpty()
                            && level.getBlockState(spot.above()).getCollisionShape(level, spot.above()).isEmpty()) {
                        RealmWarriorEntity.this.snapTo(x + 0.5, spot.getY(), z + 0.5, RealmWarriorEntity.this.getYRot(), 0.0f);
                        RealmWarriorEntity.this.getNavigation().stop();
                        return;
                    }
                }
            }
            RealmWarriorEntity.this.getNavigation().moveTo(lord, 1.15);
        }
    }

    /** Die Waffenhilfe greift an, wer den angreift, dem sie folgt – und wen er angreift (keine anderen Spieler im Frieden). */
    private final class DefendEscortGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private @Nullable LivingEntity chosen;

        DefendEscortGoal() {
            super(RealmWarriorEntity.this, false);
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            java.util.UUID id = RealmWarriorEntity.this.escortOf;
            if (id == null || !(RealmWarriorEntity.this.level() instanceof ServerLevel level)
                    || !(level.getPlayerByUUID(id) instanceof ServerPlayer lord)) {
                return false;
            }
            LivingEntity attacker = lord.getLastHurtByMob();
            LivingEntity victim = lord.getLastHurtMob();
            int now = lord.tickCount;
            if (attacker != null && now - lord.getLastHurtByMobTimestamp() < 100 && this.fair(level, lord, attacker)) {
                this.chosen = attacker;
                return true;
            }
            if (victim != null && now - lord.getLastHurtMobTimestamp() < 100 && this.fair(level, lord, victim)) {
                this.chosen = victim;
                return true;
            }
            return false;
        }

        private boolean fair(ServerLevel level, ServerPlayer lord, LivingEntity target) {
            if (!target.isAlive() || target == lord || target.distanceToSqr(RealmWarriorEntity.this) > 24.0 * 24.0
                    || target instanceof RealmWarriorEntity warrior && warrior.realm() == RealmWarriorEntity.this.realm()
                    || target instanceof RealmEnvoyEntity) {
                return false;
            }
            if (target instanceof net.minecraft.world.entity.OwnableEntity owned && owned.getOwnerReference() != null
                    && lord.getUUID().equals(owned.getOwnerReference().getUUID())) {
                return false;
            }
            if (target instanceof SoldierEntity soldier && lord.getUUID().equals(soldier.getOwnerId())) {
                return false;
            }
            return !(target instanceof Player other) || !other.isCreative() && RealmState.of(level).atWar(RealmWarriorEntity.this.realm(),
                    other.getUUID());
        }

        @Override
        public void start() {
            RealmWarriorEntity.this.setTarget(this.chosen);
            super.start();
        }
    }

    /** Jeder Tick eines Herrschers (seit 2.0 in {@link io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity}). */
    protected void lordTick(ServerLevel level) {
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel yieldLevel && this.yieldsTo(yieldLevel, source)) {
            return;   // seit 3.0.2: er ergibt sich und lebt
        }
        super.die(source);
        if (this.aboard()) {
            this.stopRiding();                                                               // er stürzt vom Streitwagen
        }
        if (this.level() instanceof ServerLevel level) {
            io.github.sirschrolli.kingdomsatwar.war.Courage.fallen(level, this, source.getEntity());
            if (this.captain != null) {
                io.github.sirschrolli.kingdomsatwar.war.captain.Captains.fallen(level, this.captain, source.getEntity() instanceof ServerPlayer victor ? victor : null);
                this.captain = null;
            }
            RealmState state = RealmState.of(level);
            if (this.role == WarriorRole.LORD) {
                state.lordFallen(this.realm());
                state.save(level);
                Component message = Component.translatable("realm.kingdomsatwar.lord_fallen", this.rulerName(), this.realm().shortName())
                        .withStyle(net.minecraft.ChatFormatting.GOLD);
                Component hint = Component.translatable("realm.kingdomsatwar.lord_fallen.hint").withStyle(net.minecraft.ChatFormatting.YELLOW);
                for (ServerPlayer player : level.players()) {
                    if (player.distanceToSqr(this) < 96.0 * 96.0) {
                        player.sendSystemMessage(message);
                        player.sendSystemMessage(hint);
                    }
                }
            } else if (this.raid == null && this.watch == null) {
                // die Besatzung der Burg (eine Turmwache wird nicht ersetzt: ihr Turm schweigt fortan)
                state.warriorFallen(this.realm());
                state.save(level);
            }
            if (source.getEntity() instanceof Player player) {
                state.save(level);
                io.github.sirschrolli.kingdomsatwar.war.Diplomacy.war(level, this.realm(), player.getUUID());
            }
        }
    }


    // =====================================================================================
    // Ausrüstung und Erscheinen
    // =====================================================================================

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        switch (this.role) {
            case FOOTMAN -> {
                this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                this.setItemSlot(EquipmentSlot.OFFHAND, this.realmShield());
            }
            case ARCHER, LONGBOWMAN, HORSE_ARCHER, DRAGON_RIDER -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            case CROSSBOWMAN, PAVISIER, DRAGONHUNTER -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            case PIKEMAN -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SPEAR));
            case HALBERDIER, GUARD -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Armory.STEEL_HALBERD.get()));
            case GREATSWORD -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.STEEL_SWORD.get()));
            case BERSERKER -> {
                this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.STEEL_AXE.get()));
                this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_AXE));
            }
            case SCOUT -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            case FIREPOT, HEALER, DRUMMER, BANNERMAN, BATTLEMAGE, ASSASSIN, LANCER, HOUND, CHARIOT -> { }
            case KNIGHT -> {
                this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.STEEL_SWORD.get()));
                this.setItemSlot(EquipmentSlot.OFFHAND, this.realmShield());
            }
            case CAPTAIN -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.STEEL_SWORD.get()));
            case LORD -> {
                ItemStack sword = new ItemStack(ModItems.STEEL_SWORD.get());
                var enchantments = this.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                sword.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 2);
                sword.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 2);
                this.setItemSlot(EquipmentSlot.MAINHAND, sword);
            }
        }
    }

    /** Ein Schild im Wappen des Reichs. */
    private ItemStack realmShield() {
        ItemStack shield = new ItemStack(Items.SHIELD);
        shield.set(DataComponents.BASE_COLOR, this.realm().field());
        shield.set(DataComponents.BANNER_PATTERNS, this.realm().heraldry(this.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN)));
        return shield;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND || reason == EntitySpawnReason.DISPENSER) {
            // der Reihe nach: Viermal dasselbe Ei zeigt alle vier Reiche
            this.setRealm(Realm.values()[Math.floorMod(nextRealm++, Realm.values().length)]);
        }
        this.setVariant(this.random.nextInt(this.role.variants()));
        this.populateDefaultEquipmentSlots(this.random, difficulty);
        this.setPersistenceRequired();
        if (this.role.mounted() && !this.isPassenger() && level instanceof ServerLevel server) {
            io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse horse = io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse.saddleUp(server, this);
            if (horse != null) {
                this.startRiding(horse, true, false);
            }
        }
        if (this.role.flies() && !this.isPassenger() && level instanceof ServerLevel server) {
            io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.SkyRiders.saddleUp(server, this,
                    reason != EntitySpawnReason.SPAWN_ITEM_USE && reason != EntitySpawnReason.COMMAND && reason != EntitySpawnReason.DISPENSER);
        }
        return data;
    }

    /** Welchem Reich der nächste dient, der aus einem Ei kommt oder herbeigerufen wird. */
    private static int nextRealm;

    /** Mit dem Rückstoß seiner Waffe reißt nur ein wuchtiger Hieb einen Schild herunter (siehe TroopFighter), nicht jeder Schlag mit der Axt. */
    @Override
    public float getSecondsToDisableBlocking() {
        return this.fighter != null ? 0.0f : super.getSecondsToDisableBlocking();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SOLDIER_HURT.get();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.SOLDIER_DEATH.get();
    }

    // =====================================================================================
    // Ziele
    // =====================================================================================

    /** Er kämpft (seit 2.0), solange er einen Gegner hat – und bringt zu Ende, was er begonnen hat. */
    private final class FightGoal extends Goal {
        private final io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter fighter;

        FightGoal(io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter fighter) {
            this.fighter = fighter;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (RealmWarriorEntity.this.drives()) {
                return false;
            }
            LivingEntity target = RealmWarriorEntity.this.getTarget();
            return this.fighter.busy() || this.fighter.ordered()
                    || target != null && target.isAlive() && (!RealmWarriorEntity.this.holdsPost() || RealmWarriorEntity.this.distanceToSqr(target) < 48.0 * 48.0);
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            RealmWarriorEntity.this.setAggressive(true);
        }

        @Override
        public void stop() {
            RealmWarriorEntity.this.setAggressive(false);
            RealmWarriorEntity.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = RealmWarriorEntity.this.getTarget();
            if (!(RealmWarriorEntity.this.level() instanceof ServerLevel level)) {
                return;
            }
            if (this.fighter.ordered()) {
                this.fighter.obey(level);
            } else if (target != null && target.isAlive()) {
                this.fighter.fight(level, target);
            }
        }
    }

    /** Heerhaufen: ohne Gegner weiter zum Ziel (Stadtbanner, beim Abzug der Sammelplatz), alle zwei Sekunden neu geplant. */
    private final class MarchGoal extends Goal {
        private int repath;

        MarchGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            BlockPos goal = RealmWarriorEntity.this.raidGoal;
            return RealmWarriorEntity.this.raid != null && goal != null && RealmWarriorEntity.this.getTarget() == null
                    && !RealmWarriorEntity.this.blockPosition().closerThan(goal, 3.5);
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void tick() {
            if (--this.repath > 0) {
                return;
            }
            this.repath = 40;
            BlockPos goal = RealmWarriorEntity.this.raidGoal;
            if (goal == null) {
                return;
            }
            Vec3 from = RealmWarriorEntity.this.position();
            Vec3 to = Vec3.atBottomCenterOf(goal);
            // weite Wege in Etappen (höchstens 24 Blöcke je Plan)
            Vec3 step = from.distanceTo(to) > 24.0 ? from.add(to.subtract(from).normalize().scale(24.0)) : to;
            if (step != to) {
                int y = RealmWarriorEntity.this.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Mth.floor(step.x), Mth.floor(step.z));
                step = new Vec3(step.x, y, step.z);
            }
            RealmWarriorEntity.this.getNavigation().moveTo(step.x, step.y, step.z, 1.0);
        }

        @Override
        public void stop() {
            RealmWarriorEntity.this.getNavigation().stop();
        }
    }

    private final class ReturnToPostGoal extends Goal {
        ReturnToPostGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private double limit() {
            return RealmWarriorEntity.this.role.patrols() ? 7.0 : 1.2;
        }

        @Override
        public boolean canUse() {
            BlockPos post = RealmWarriorEntity.this.post;
            return post != null && RealmWarriorEntity.this.getTarget() == null
                    && !RealmWarriorEntity.this.blockPosition().closerThan(post, this.limit());
        }

        @Override
        public boolean canContinueToUse() {
            return RealmWarriorEntity.this.getTarget() == null && RealmWarriorEntity.this.post != null
                    && !RealmWarriorEntity.this.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos post = RealmWarriorEntity.this.post;
            if (post != null) {
                RealmWarriorEntity.this.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.9);
            }
        }
    }

    /** Fußknechte und Hauptmann gehen in Ruhe gemächlich um ihren Posten. */
    private final class PatrolGoal extends Goal {
        PatrolGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return RealmWarriorEntity.this.post != null && RealmWarriorEntity.this.getTarget() == null
                    && RealmWarriorEntity.this.random.nextInt(this.reducedTickDelay(120)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return !RealmWarriorEntity.this.getNavigation().isDone() && RealmWarriorEntity.this.getTarget() == null;
        }

        @Override
        public void start() {
            BlockPos post = RealmWarriorEntity.this.post;
            if (post == null) {
                return;
            }
            Vec3 target = DefaultRandomPos.getPosTowards(RealmWarriorEntity.this, 6, 2, Vec3.atBottomCenterOf(post), Math.PI / 2);
            if (target != null) {
                RealmWarriorEntity.this.getNavigation().moveTo(target.x, target.y, target.z, 0.6);
            }
        }
    }


    /** Nur der Fürst eines Reichs ist ein Boss, gegen den man gemeinsam kämpft (mit Bossleiste). */
    @Override
    public boolean isPartyBoss() {
        return this.role() == WarriorRole.LORD;
    }
}
