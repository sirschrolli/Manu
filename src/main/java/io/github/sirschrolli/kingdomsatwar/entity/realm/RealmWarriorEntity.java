package io.github.sirschrolli.kingdomsatwar.entity.realm;

import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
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
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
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
 */
public class RealmWarriorEntity extends Monster implements CrossbowAttackMob, io.github.sirschrolli.kingdomsatwar.entity.boss.PartyBoss {
    /** Die Kennung des Reichs (seit 3.0: daraus kennt auch der Client Farben und Wappen). */
    private static final EntityDataAccessor<String> DATA_REALM = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.STRING);
    /** Der Zuschlag auf die Lebenskraft wehrhafter Reiche. */
    private static final net.minecraft.resources.Identifier STALWART = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("realm_stalwart");
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(RealmWarriorEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_CHARGING = SynchedEntityData.defineId(RealmWarriorEntity.class,
            EntityDataSerializers.BOOLEAN);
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
    /** Nur im Spiel (Client): wie weit er schon niedergekniet ist (0 bis 1), für das Modell. */
    private float kneel;
    private float kneelO;
    private final @Nullable ServerBossEvent bossEvent;
    private int shieldTicks;
    private int shieldCooldown;
    private int lastHurtTick = -1000;
    private boolean drankPotion;

    public RealmWarriorEntity(EntityType<? extends RealmWarriorEntity> type, Level level, WarriorRole role) {
        super(type, level);
        this.role = role;
        this.setBase(Attributes.MAX_HEALTH, role.health());
        this.setBase(Attributes.ARMOR, role.armor());
        this.setBase(Attributes.ARMOR_TOUGHNESS, role.toughness());
        this.setBase(Attributes.ATTACK_DAMAGE, role.attack());
        this.setBase(Attributes.MOVEMENT_SPEED, role.speed());
        this.setBase(Attributes.KNOCKBACK_RESISTANCE, role.knockback());
        this.setHealth(this.getMaxHealth());
        this.xpReward = role.xp();
        if (this.navigation instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
        if (role.ranged()) {
            this.goalSelector.addGoal(3, new HoldAndShootGoal());
        } else {
            this.goalSelector.addGoal(3, new MeleeAttackGoal(this, role == WarriorRole.LORD ? 1.1 : 1.15, true));
        }
        if (role.patrols()) {
            this.goalSelector.addGoal(6, new PatrolGoal());
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.05f);
        }
        if (role == WarriorRole.LORD) {
            this.bossEvent = new ServerBossEvent(Mth.createInsecureUUID(this.random), this.getDisplayName(), BossEvent.BossBarColor.RED,
                    BossEvent.BossBarOverlay.NOTCHED_10);
            this.setDropChance(EquipmentSlot.MAINHAND, 1.0f);
        } else {
            this.bossEvent = null;
        }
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
    // Daten
    // =====================================================================================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REALM, Realm.EISENMARK.id());
        builder.define(DATA_VARIANT, (byte) 0);
        builder.define(DATA_CHARGING, false);
    }

    public Realm realm() {
        return Realm.byId(this.entityData.get(DATA_REALM));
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
        if (this.bossEvent != null) {
            this.bossEvent.setName(this.getDisplayName());
            this.bossEvent.setColor(barColor(realm));
        }
    }

    public int variant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, this.role.variants() - 1));
    }

    public boolean isChargingCrossbow() {
        return this.entityData.get(DATA_CHARGING);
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
        output.putString("Realm", this.realm().id());
        output.putInt("Variant", this.variant());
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
        output.putBoolean("DrankPotion", this.drankPotion);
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
        this.setRealm(Realm.byId(input.getStringOr("Realm", Realm.EISENMARK.id())));
        this.setVariant(input.getIntOr("Variant", 0));
        this.castle = input.getInt("CastleX").isPresent()
                ? new BlockPos(input.getIntOr("CastleX", 0), input.getIntOr("CastleY", 0), input.getIntOr("CastleZ", 0)) : null;
        if (input.getInt("PostX").isPresent()) {
            this.setPost(new BlockPos(input.getIntOr("PostX", 0), input.getIntOr("PostY", 0), input.getIntOr("PostZ", 0)), this.castle);
        }
        this.drankPotion = input.getBooleanOr("DrankPotion", false);
        java.util.UUID raidId = input.read("Raid", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        BlockPos goal = input.read("RaidGoal", BlockPos.CODEC).orElse(null);
        if (raidId != null && goal != null) {
            this.joinRaid(raidId, goal);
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
            return this.realm().ruler();
        }
        return Component.translatable("entity.kingdomsatwar.realm_warrior.of", super.getTypeName(), this.realm().shortName());
    }

    private static BossEvent.BossBarColor barColor(Realm realm) {
        return realm.barColor();
    }

    // =====================================================================================
    // Wer ist Feind?
    // =====================================================================================

    /** Wie weit sich der Krieger vom Posten löst, um zu kämpfen. */
    private double engageRadius() {
        return switch (this.role) {
            case KNIGHT -> 14.0;
            case LORD -> 12.0;
            case ARCHER, CROSSBOWMAN -> 4.0;
            default -> 40.0;
        };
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
        if (target instanceof RealmWarriorEntity || !target.isAlive() || this.yielded > 0 || this.escortOf != null) {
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
        if (target instanceof Player player) {
            return !player.isCreative() && !player.isSpectator() && state.atWar(this.realm(), player.getUUID())
                    && !io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), player);
        }
        if (target instanceof SoldierEntity || target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity) {
            java.util.UUID owner = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar.ownerOf(target);
            boolean airborne = target instanceof io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity dragon && dragon.isFlying();
            return owner != null && state.atWar(this.realm(), owner) && (!airborne || this.role.ranged());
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
        if (this.yielded > 0) {
            // er kniet (zum Spieler hin, dem er sich ergeben hat), bis er abzieht
            this.setTarget(null);
            this.navigation.stop();
            this.setPose(net.minecraft.world.entity.Pose.SITTING);
            this.setYRot(this.yieldYaw);
            this.setYBodyRot(this.yieldYaw);
            this.setYHeadRot(this.yieldYaw);
            if (--this.yielded <= 0) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.6, 0.3,
                        0.02);
                this.discard();
            }
            return;
        }
        if (this.escortOf != null && this.tickCount % 20 == 7) {
            this.escortTick(level);
        }
        // seit 3.0.2: wer willkommen ist (weiße Fahne, Vertrag), den lassen sie wieder in Ruhe
        if (this.tickCount % 10 == 3 && this.getTarget() instanceof Player wanted
                && io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), wanted)) {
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
        this.updateShield();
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

    private boolean hasShield() {
        return this.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
    }

    /** Wer einen Schild trägt, hebt ihn gegen Schützen und auf dem Weg zum Gegner und senkt ihn zum Zuschlagen. */
    private void updateShield() {
        if (!this.hasShield()) {
            return;
        }
        if (this.shieldCooldown > 0) {
            this.shieldCooldown--;
        }
        LivingEntity target = this.getTarget();
        if (this.isUsingItem() && this.getUsedItemHand() == InteractionHand.OFF_HAND) {
            boolean close = target != null && this.distanceToSqr(target) < 3.2 * 3.2;
            if (--this.shieldTicks <= 0 || close || target == null && this.tickCount - this.lastHurtTick > 40) {
                this.stopUsingItem();
                this.shieldCooldown = 20 + this.random.nextInt(20);
            }
        } else if (target != null && this.shieldCooldown <= 0 && !this.isUsingItem()) {
            double distance = this.distanceToSqr(target);
            boolean shooter = target.getMainHandItem().getItem() instanceof BowItem || target.getMainHandItem().getItem() instanceof CrossbowItem;
            if (shooter && distance < 20.0 * 20.0 && distance > 4.0 * 4.0 || distance > 5.0 * 5.0 && distance < 9.0 * 9.0
                    && this.random.nextInt(30) == 0) {
                this.startUsingItem(InteractionHand.OFF_HAND);
                this.shieldTicks = 40 + this.random.nextInt(20);
            }
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.isUsingItem()) {
            this.stopUsingItem();
        }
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
        if (source.getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()
                && !RealmState.of(level).isConquered(this.realm())) {
            if (io.github.sirschrolli.kingdomsatwar.war.Diplomacy.whiteFlag(player)) {
                // Verrat unter der weißen Fahne
                io.github.sirschrolli.kingdomsatwar.war.Diplomacy.treachery(level, player, this.realm());
            } else if (io.github.sirschrolli.kingdomsatwar.war.Diplomacy.welcome(level, this.realm(), player)) {
                // wer mit einem Vertrag einen Krieger des Reichs angreift, bricht ihn
                io.github.sirschrolli.kingdomsatwar.war.Diplomacy.war(level, this.realm(), player.getUUID());
            }
        }
        this.lastHurtTick = this.tickCount;
        return super.hurtServer(level, source, amount);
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
                : this.role == WarriorRole.CAPTAIN ? io.github.sirschrolli.kingdomsatwar.war.Diplomacy.CAPTAIN_YIELDS : 0.0f;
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
        this.yielded = 60;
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
        this.setPose(net.minecraft.world.entity.Pose.SITTING);
        String name = io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierNames.random(this.random, false);
        ItemStack parole = io.github.sirschrolli.kingdomsatwar.item.ParoleItem.of(this.realm(), this.role, name);
        Component who = Component.translatable("diplomacy.kingdomsatwar.rank." + this.role.id()).append(" " + name);
        player.getInventory().placeItemBackInInventory(parole, net.minecraft.util.Prediction.SERVER_ONLY);
        player.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.yields", who, this.realm().displayName())
                .withStyle(net.minecraft.ChatFormatting.GOLD));
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/parole");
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

    /** Hat sich ergeben und kniet noch? */
    public boolean hasYielded() {
        return this.yielded > 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.kneelO = this.kneel;
            this.kneel = Mth.approach(this.kneel, this.getPose() == net.minecraft.world.entity.Pose.SITTING ? 1.0f : 0.0f, 0.2f);
        }
    }

    /** Für das Modell: wie weit er niedergekniet ist (0 steht, 1 kniet). */
    public float kneel(float partialTicks) {
        return Mth.lerp(partialTicks, this.kneelO, this.kneel);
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
            RealmWarriorEntity.this.navigation.stop();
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
                        RealmWarriorEntity.this.navigation.stop();
                        return;
                    }
                }
            }
            RealmWarriorEntity.this.navigation.moveTo(lord, 1.15);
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

    /** Der Herrscher: Leiste für die Spieler in der Nähe, einmal ein Heiltrank in höchster Not, Wut bei halber Kraft. */
    private void lordTick(ServerLevel level) {
        if (this.bossEvent == null) {
            return;
        }
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        if (this.tickCount % 10 == 0) {
            for (ServerPlayer player : level.players()) {
                boolean close = player.distanceToSqr(this) < 28.0 * 28.0 && this.getTarget() != null;
                if (close) {
                    this.bossEvent.addPlayer(player);
                } else {
                    this.bossEvent.removePlayer(player);
                }
            }
        }
        if (!this.drankPotion && this.getHealth() < this.getMaxHealth() * 0.3f && this.getTarget() != null) {
            this.drankPotion = true;
            this.heal(60.0f);
            this.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 0));
            this.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 400, 0));
            this.playSound(SoundEvents.GENERIC_DRINK.value(), 1.0f, 0.9f);
            this.playSound(ModSounds.SOLDIER_WARCRY.get(), 0.9f, 1.0f);     // seit 4.0.9 sein Kampfschrei statt des Verwüsters
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (this.bossEvent != null) {
            this.bossEvent.removePlayer(player);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel yieldLevel && this.yieldsTo(yieldLevel, source)) {
            return;   // seit 3.0.2: er ergibt sich und lebt
        }
        super.die(source);
        if (this.bossEvent != null) {
            this.bossEvent.removeAllPlayers();
        }
        if (this.level() instanceof ServerLevel level) {
            RealmState state = RealmState.of(level);
            if (this.role == WarriorRole.LORD) {
                state.lordFallen(this.realm());
                state.save(level);
                Component message = Component.translatable("realm.kingdomsatwar.lord_fallen", this.realm().ruler(), this.realm().shortName())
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
    // Fernkampf
    // =====================================================================================

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (this.role.crossbow()) {
            this.performCrossbowAttack(this, 1.6f);
            return;
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack bow = this.getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, item -> item instanceof BowItem));
        ItemStack arrowStack = new ItemStack(Items.ARROW);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, arrowStack, power, bow);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333) - arrow.getY();
        double dz = target.getZ() - this.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        Projectile.spawnProjectileUsingShoot(arrow, level, arrowStack, dx, dy + distance * 0.2, dz, 1.7f, 4.0f * this.realm().aimFactor());
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f / (this.random.nextFloat() * 0.4f + 0.8f));
    }

    /** Die Streuung der Armbrust: gute Schützen zielen genauer, schlechte schlechter. */
    @Override
    public float rangedAttackUncertainty(Level level) {
        return (14 - level.getDifficulty().getId() * 4) * this.realm().aimFactor();
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        this.entityData.set(DATA_CHARGING, charging);
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    @Override
    public boolean canUseNonMeleeWeapon(ItemStack stack) {
        return stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem;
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
            case ARCHER -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            case CROSSBOWMAN -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            case KNIGHT -> {
                this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.STEEL_SWORD.get()));
                this.setItemSlot(EquipmentSlot.OFFHAND, this.realmShield());
            }
            case CAPTAIN -> this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.STEEL_AXE.get()));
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
            this.setRealm(Realm.values()[this.random.nextInt(Realm.values().length)]);
        }
        this.setVariant(this.random.nextInt(this.role.variants()));
        this.populateDefaultEquipmentSlots(this.random, difficulty);
        this.setPersistenceRequired();
        return data;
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

    /** Ohne Gegner zurück zum Posten. */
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
            RealmWarriorEntity.this.navigation.moveTo(step.x, step.y, step.z, 1.0);
        }

        @Override
        public void stop() {
            RealmWarriorEntity.this.navigation.stop();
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
                    && !RealmWarriorEntity.this.navigation.isDone();
        }

        @Override
        public void start() {
            BlockPos post = RealmWarriorEntity.this.post;
            if (post != null) {
                RealmWarriorEntity.this.navigation.moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.9);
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
            return !RealmWarriorEntity.this.navigation.isDone() && RealmWarriorEntity.this.getTarget() == null;
        }

        @Override
        public void start() {
            BlockPos post = RealmWarriorEntity.this.post;
            if (post == null) {
                return;
            }
            Vec3 target = DefaultRandomPos.getPosTowards(RealmWarriorEntity.this, 6, 2, Vec3.atBottomCenterOf(post), Math.PI / 2);
            if (target != null) {
                RealmWarriorEntity.this.navigation.moveTo(target.x, target.y, target.z, 0.6);
            }
        }
    }

    /**
     * Schützen halten ihre Stellung: sie zielen, solange sie den Gegner sehen und er in Reichweite ist, spannen Bogen oder
     * Armbrust und schießen – ohne die Mauer zu verlassen.
     */
    private final class HoldAndShootGoal extends Goal {
        private static final double RANGE = 26.0;
        private int cooldown;
        private int seen;

        HoldAndShootGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = RealmWarriorEntity.this.getTarget();
            return target != null && target.isAlive() && RealmWarriorEntity.this.distanceToSqr(target) < RANGE * RANGE;
        }

        @Override
        public void start() {
            RealmWarriorEntity.this.setAggressive(true);
            RealmWarriorEntity.this.navigation.stop();
        }

        @Override
        public void stop() {
            RealmWarriorEntity.this.setAggressive(false);
            this.seen = 0;
            if (RealmWarriorEntity.this.isUsingItem()) {
                RealmWarriorEntity.this.stopUsingItem();
            }
            RealmWarriorEntity.this.setChargingCrossbow(false);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            RealmWarriorEntity self = RealmWarriorEntity.this;
            LivingEntity target = self.getTarget();
            if (target == null) {
                return;
            }
            self.getLookControl().setLookAt(target, 30.0f, 30.0f);
            boolean visible = self.getSensing().hasLineOfSight(target);
            this.seen = visible ? this.seen + 1 : 0;
            if (this.cooldown > 0) {
                this.cooldown--;
            }
            if (self.role.crossbow()) {
                this.crossbow(self, target, visible);
            } else {
                this.bow(self, target, visible);
            }
        }

        private void bow(RealmWarriorEntity self, LivingEntity target, boolean visible) {
            if (self.isUsingItem()) {
                if (!visible && this.seen < -40) {
                    self.stopUsingItem();
                    return;
                }
                int ticks = self.getTicksUsingItem();
                if (visible && ticks >= 20) {
                    self.stopUsingItem();
                    self.performRangedAttack(target, BowItem.getPowerForTime(ticks));
                    this.cooldown = Math.round((20 + self.random.nextInt(15)) * self.realm().shotPauseFactor());
                }
            } else if (this.cooldown <= 0 && visible && this.seen > 5) {
                self.startUsingItem(ProjectileUtil.getWeaponHoldingHand(self, item -> item instanceof BowItem));
            }
        }

        private void crossbow(RealmWarriorEntity self, LivingEntity target, boolean visible) {
            ItemStack weapon = self.getItemInHand(ProjectileUtil.getWeaponHoldingHand(self, item -> item instanceof CrossbowItem));
            if (!(weapon.getItem() instanceof CrossbowItem)) {
                return;
            }
            if (CrossbowItem.isCharged(weapon)) {
                if (visible && this.seen > 8 && this.cooldown <= 0) {
                    self.performRangedAttack(target, 1.0f);
                    this.cooldown = Math.round((25 + self.random.nextInt(20)) * self.realm().shotPauseFactor());
                }
            } else if (self.isUsingItem()) {
                if (self.getTicksUsingItem() >= CrossbowItem.getChargeDuration(weapon, self)) {
                    self.releaseUsingItem();
                    self.setChargingCrossbow(false);
                }
            } else if (this.cooldown <= 0) {
                self.startUsingItem(ProjectileUtil.getWeaponHoldingHand(self, item -> item instanceof CrossbowItem));
                self.setChargingCrossbow(true);
            }
        }
    }

    /** Nur der Fürst eines Reichs ist ein Boss, gegen den man gemeinsam kämpft (mit Bossleiste). */
    @Override
    public boolean isPartyBoss() {
        return this.role() == WarriorRole.LORD;
    }
}
