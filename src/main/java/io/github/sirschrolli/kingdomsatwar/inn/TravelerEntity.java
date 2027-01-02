package io.github.sirschrolli.kingdomsatwar.inn;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CoinTrader;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.entity.creature.Companions;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageTrades;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Reisender, der abends in einer Herberge einkehrt (seit 3.2.6, im Spiel seit 3.2.12 – wann und wo er kommt: {@link Travelers}):
 * ein {@link Kind#PILGRIM Pilger}, ein {@link Kind#MERCHANT Kaufmann}
 * oder ein {@link Kind#MERCENARY Söldner}. Er kommt in der Dämmerung über die Straße, bleibt in der Schankstube beim Gästebuch, nimmt
 * sich eines der Gästebetten ({@link #bed()}) und schläft darin, bis es Tag wird. Am Morgen zieht er weiter – er geht ein Stück die
 * Straße hinunter und ist fort.
 *
 * <p>Ein Rechtsklick: Er erzählt, was er unterwegs gehört hat ({@link TravelerNews}) – Richtung und Entfernung umsonst –, und öffnet
 * seinen Laden: gegen Münzen zeichnet er die Stelle mit einem roten X auf eine Karte, der Kaufmann verkauft seltene Waren, und der
 * Söldner lässt sich für einen Tag anwerben: Dann folgt er seinem Herrn, beschützt ihn und kämpft mit dem Schwert, bis der Tag um ist.
 *
 * <p>Drei Gesichter je Art (das dritte ist eine Frau); Texturen aus tools/generate_travelers.py.
 */
public class TravelerEntity extends PathfinderMob implements CoinTrader, io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(TravelerEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(TravelerEntity.class, EntityDataSerializers.BYTE);

    /** Die Arten der Reisenden. */
    public enum Kind {
        /** Erzählt, wo Bauwerke, Heiligtümer und Dungeons liegen. */
        PILGRIM,
        /** Erzählt, was die Reiche tun (Krieg, Bündnisse, Eroberungen), und verkauft seltene Waren. */
        MERCHANT,
        /** Weiß von Banditenlagern und gesuchten Hauptleuten und lässt sich für einen Tag anwerben. */
        MERCENARY;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static Kind byIndex(int index) {
            Kind[] all = values();
            return all[Mth.clamp(index, 0, all.length - 1)];
        }
    }

    /** Anzahl der Gesichter je Art (das letzte ist eine Frau). */
    public static final int VARIANTS = 3;
    /** So weit entfernt er sich abends vom Gästebuch. */
    public static final int HOME_RADIUS = 7;
    /** So lange dient ein angeworbener Söldner (ein Tag). */
    public static final long SERVICE = 24000L;
    /** Was ein Söldner für einen Tag verlangt (Bronze, vor Rabatt und Härte). */
    public static final int HIRE_PRICE = 27;
    /** Das Angebot „für einen Tag anwerben“. */
    public static final String HIRE_OFFER = "hire";
    /** Das Angebot „Karte mit rotem X“ zu dem, wovon er erzählt hat. */
    public static final String RUMOR_MAP = "rumor_map";
    /** Ab dieser Tageszeit wird geschlafen, … */
    static final long SLEEP_FROM = 12500L;
    /** … bis zu dieser. */
    static final long WAKE = 23500L;

    private String personName = "";
    private @Nullable BlockPos register;
    private @Nullable BlockPos bed;
    /** Ab wann (Uhr der Oberwelt) er weiterzieht; 0: nie von selbst. */
    private long departure;
    private boolean leaving;
    private int leavingTicks;

    private boolean newsKnown;
    private @Nullable Component news;
    private @Nullable BlockPos newsTarget;
    private @Nullable Component newsPlace;

    private @Nullable UUID employer;
    private long serviceUntil;

    private long tradeSeed;
    private int tradesUsed;
    private long closedUntil;
    private @Nullable Player customer;
    private int customerTicks;

    public TravelerEntity(EntityType<? extends TravelerEntity> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.ATTACK_DAMAGE, 1.0).add(Attributes.ARMOR, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_KIND, (byte) 0);
        builder.define(DATA_VARIANT, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(0, new io.github.sirschrolli.kingdomsatwar.entity.soldier.DodgeFuseGoal(this) {
            @Override
            public boolean canUse() {
                return TravelerEntity.this.isEmployed() && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 0.8, true) {
            @Override
            public boolean canUse() {
                return TravelerEntity.this.isEmployed() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return TravelerEntity.this.isEmployed() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new ServeGoal());
        this.goalSelector.addGoal(3, new FollowGoal());
        this.goalSelector.addGoal(3, new SleepGoal());
        this.goalSelector.addGoal(4, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(5, new LeaveGoal());
        this.goalSelector.addGoal(5, new InnGoal());
        this.goalSelector.addGoal(6, new SitGoal());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.4f));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.45, 0.004f) {
            @Override
            public boolean canUse() {
                return !TravelerEntity.this.isEmployed() && !TravelerEntity.this.leaving && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new GuardGoal());
    }

    // =====================================================================================
    // Art, Gesicht, Name
    // =====================================================================================

    public Kind kind() {
        return Kind.byIndex(this.entityData.get(DATA_KIND));
    }

    public int getVariant() {
        return Mth.clamp(this.entityData.get(DATA_VARIANT), 0, VARIANTS - 1);
    }

    @Override
    public String trade() {
        return this.kind().id();
    }

    /** Ein Platz in der Schankstube. */
    private final io.github.sirschrolli.kingdomsatwar.entity.villager.Seating seating = new io.github.sirschrolli.kingdomsatwar.entity.villager.Seating(this);

    public io.github.sirschrolli.kingdomsatwar.entity.villager.Seating seating() {
        return this.seating;
    }

    @Override
    public boolean seated() {
        return this.seating.busy();
    }

    @Override
    public @Nullable BlockPos claimed() {
        return this.seating.seat();
    }

    @Override
    public void treat(ItemStack stack) {
        if (!this.isEmployed()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, stack);
            this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
        }
    }

    @Override
    public boolean isFeminine() {
        return this.getVariant() == VARIANTS - 1;
    }

    public static Identifier texture(Kind kind, int variant) {
        return KingdomsAtWar.id("textures/entity/traveler/" + kind.id() + "_" + (Mth.clamp(variant, 0, VARIANTS - 1) + 1) + ".png");
    }

    public Identifier texture() {
        return texture(this.kind(), this.getVariant());
    }

    public String personName() {
        return this.personName;
    }

    /** „Pilger Konrad“, „Kauffrau Mathilde“, „Söldner Ulf“. */
    public Component title() {
        return Component.translatable("entity.kingdomsatwar.traveler." + this.kind().id() + (this.isFeminine() ? ".titled_female" : ".titled"),
                this.personName.isEmpty() ? "?" : this.personName);
    }

    /**
     * Richtet einen Reisenden ein: Art, Gesicht, Name, die Herberge (ihr Gästebuch), das Gästebett, das er sich nimmt, und wann er
     * weiterzieht.
     */
    public void setup(Kind kind, int variant, String name, @Nullable BlockPos register, @Nullable BlockPos bed, long departure) {
        this.entityData.set(DATA_KIND, (byte) kind.ordinal());
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, VARIANTS - 1));
        this.personName = name;
        this.register = register == null ? null : register.immutable();
        this.bed = bed == null ? null : bed.immutable();
        this.departure = departure;
        this.tradeSeed = this.random.nextLong();
        if (this.register != null) {
            this.setHomeTo(this.register, HOME_RADIUS);
        }
        this.applyKind();
        this.updateName();
    }

    /** Der Söldner ist zäher und trägt unter dem Gambeson ein Kettenhemd. */
    private void applyKind() {
        boolean fighter = this.kind() == Kind.MERCENARY;
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(fighter ? 30.0 : 20.0);
        }
        AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(fighter ? 6.0 : 0.0);
        }
        this.setHealth(this.getMaxHealth());
    }

    private void updateName() {
        this.setCustomName(this.title().copy().withStyle(this.isEmployed() ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        this.setCustomNameVisible(this.isEmployed());
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        if (this.personName.isEmpty()) {
            // aus dem Befehl oder dem Spawn-Ei: eine zufällige Art ohne Herberge; er bleibt einen Tag
            int variant = this.random.nextInt(VARIANTS);
            this.setup(Kind.byIndex(this.random.nextInt(Kind.values().length)), variant, TownNames.citizen(this.random, variant == VARIANTS - 1),
                    null, null, level.getLevel().getOverworldClockTime() + SERVICE);
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    public @Nullable BlockPos register() {
        return this.register;
    }

    /** Das Gästebett (Kopfende), das er sich genommen hat – oder {@code null}. */
    public @Nullable BlockPos bed() {
        return this.bed;
    }

    public long departure() {
        return this.departure;
    }

    public boolean isLeaving() {
        return this.leaving;
    }

    // =====================================================================================
    // Tageslauf
    // =====================================================================================

    private long dayTime() {
        return Math.floorMod(this.level().getOverworldClockTime(), 24000L);
    }

    boolean night() {
        long t = this.dayTime();
        return t >= SLEEP_FROM && t < WAKE;
    }

    /** Das Gästebett, wenn es noch steht. */
    private @Nullable BlockState bedState() {
        if (this.bed == null) {
            return null;
        }
        BlockState state = this.level().getBlockState(this.bed);
        return state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD ? state : null;
    }

    /** Er zieht weiter: Das Bett wird frei, er geht die Straße hinunter und ist bald fort. */
    public void depart() {
        if (this.isSleeping()) {
            this.stopSleeping();
        }
        this.leaving = true;
        this.leavingTicks = 0;
        this.bed = null;
        this.clearHome();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.customer != null && (--this.customerTicks <= 0 || !this.customer.isAlive() || this.customer.distanceToSqr(this) > 64.0)) {
            this.setCustomer(null);
        }
        if (this.tickCount % 20 != 0) {
            return;
        }
        long now = level.getOverworldClockTime();
        if (this.isEmployed()) {
            if (now >= this.serviceUntil || now < this.serviceUntil - SERVICE - 200L) {
                this.dismiss(level);
            }
            return;
        }
        if (this.leaving) {
            this.leavingTicks += 20;
            if (this.leavingTicks > 400 && !this.seen() || this.leavingTicks > 3600) {
                this.discard();
            }
            return;
        }
        if (this.departure > 0L && now > this.departure + 12000L && !this.seen()) {
            // lange nicht geladen gewesen: längst weitergezogen
            this.discard();
            return;
        }
        boolean innGone = this.register != null && !level.getBlockState(this.register).is(Inns.INN_REGISTER.get());
        if (innGone || this.departure > 0L && now >= this.departure && !this.isSleeping()) {
            this.depart();
        }
    }

    /** Sieht ihn gerade jemand (nah dran oder mit freiem Blick)? Dann verschwindet er nicht vor dessen Augen. */
    boolean seen() {
        return seen(this, this.position());
    }

    static boolean seen(Mob mob, Vec3 at) {
        return seen(mob.level(), at);
    }

    /** Sieht gerade ein Spieler diese Stelle (nah dran oder mit freiem Blick)? */
    static boolean seen(Level level, Vec3 at) {
        for (Player player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            double d = player.distanceToSqr(at);
            if (d < 16 * 16) {
                return true;
            }
            if (d < 80 * 80 && level.clip(new ClipContext(player.getEyePosition(), at.add(0.0, 1.2, 0.0), ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Der Söldner
    // =====================================================================================

    public boolean isEmployed() {
        return this.employer != null;
    }

    public @Nullable UUID employerId() {
        return this.employer;
    }

    public long serviceUntil() {
        return this.serviceUntil;
    }

    /** Der Herr, wenn er in derselben Welt ist. */
    public @Nullable ServerPlayer employer() {
        if (this.employer == null || !(this.level() instanceof ServerLevel level)) {
            return null;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(this.employer);
        return player != null && player.level() == level && player.isAlive() && !player.isSpectator() ? player : null;
    }

    /** Warum er sich von diesem Spieler (noch) nicht anwerben lässt – oder {@code null}: er lässt sich anwerben. */
    public @Nullable Component hireRefusal(Player player) {
        if (this.kind() != Kind.MERCENARY) {
            return Component.translatable("traveler.kingdomsatwar.hire.not_for_hire");
        }
        if (this.employer != null) {
            return Component.translatable(this.employer.equals(player.getUUID()) ? "traveler.kingdomsatwar.hire.already_yours"
                    : "traveler.kingdomsatwar.hire.taken");
        }
        return null;
    }

    /** Angeworben: Er folgt seinem Herrn einen Tag lang und kämpft für ihn. */
    public void hire(ServerPlayer player) {
        if (this.isSleeping()) {
            this.stopSleeping();
        }
        this.employer = player.getUUID();
        this.serviceUntil = player.level().getOverworldClockTime() + SERVICE;
        this.leaving = false;
        this.bed = null;
        this.clearHome();
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
        this.updateName();
        this.playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.0f, 0.9f);
        player.sendSystemMessage(says(this, Component.translatable("traveler.kingdomsatwar.hire.hired")));
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/inn_hire");
    }

    /** Der Tag ist um: Er verabschiedet sich und zieht weiter. */
    public void dismiss(ServerLevel level) {
        ServerPlayer player = this.employer == null ? null : level.getServer().getPlayerList().getPlayer(this.employer);
        if (player != null) {
            player.sendSystemMessage(says(this, Component.translatable("traveler.kingdomsatwar.hire.farewell")));
        }
        this.employer = null;
        this.setTarget(null);
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.updateName();
        this.depart();
    }

    /** Ein Gegner, gegen den der Söldner für seinen Herrn kämpft (seit 1.1.4 auch Creeper): nie ein Spieler, kein Bewohner, kein zahmes Tier. */
    boolean foe(@Nullable LivingEntity target, LivingEntity employer, boolean attacker) {
        if (target == null || !target.isAlive() || target == this || target == employer || target instanceof Player
                || target instanceof TravelerEntity || !(target instanceof Creeper) && !Companions.wantsToAttack(target, employer)) {
            return false;
        }
        return target instanceof Enemy || attacker && target instanceof Mob;
    }

    /** Wen er sich als Nächstes vornimmt: wer den Herrn (oder ihn) angreift, wen der Herr angreift, ein Ungeheuer nahe beim Herrn. */
    private @Nullable LivingEntity pickFoe(ServerPlayer employer) {
        LivingEntity hurt = employer.getLastHurtByMob();
        if (hurt != null && employer.tickCount - employer.getLastHurtByMobTimestamp() < 200 && this.foe(hurt, employer, true)) {
            return hurt;
        }
        LivingEntity mine = this.getLastHurtByMob();
        if (mine != null && this.tickCount - this.getLastHurtByMobTimestamp() < 200 && this.foe(mine, employer, true)) {
            return mine;
        }
        LivingEntity hit = employer.getLastHurtMob();
        if (hit != null && employer.tickCount - employer.getLastHurtMobTimestamp() < 200 && this.foe(hit, employer, false)) {
            return hit;
        }
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Mob mob : this.level().getEntitiesOfClass(Mob.class, employer.getBoundingBox().inflate(10.0, 4.0, 10.0),
                m -> m instanceof Enemy && this.foe(m, employer, false))) {
            boolean threat = mob.getTarget() == employer || mob.getTarget() == this || mob.distanceToSqr(employer) < 6.0 * 6.0;
            double d = mob.distanceToSqr(this);
            if (threat && d < bestDist && this.getSensing().hasLineOfSight(mob)) {
                best = mob;
                bestDist = d;
            }
        }
        return best;
    }

    /** Teleportiert ihn neben den Herrn (wenn der zu weit weg ist), auf festen Boden. */
    private boolean teleportNear(ServerPlayer employer) {
        BlockPos center = employer.blockPosition();
        for (int i = 0; i < 12; i++) {
            int dx = this.random.nextInt(7) - 3;
            int dz = this.random.nextInt(7) - 3;
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2) {
                continue;
            }
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos pos = center.offset(dx, dy, dz);
                if (standable(this.level(), pos) && this.level().noCollision(this, this.getBoundingBox().move(
                        pos.getX() + 0.5 - this.getX(), pos.getY() - this.getY(), pos.getZ() + 0.5 - this.getZ()))) {
                    this.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.getYRot(), this.getXRot());
                    this.getNavigation().stop();
                    return true;
                }
            }
        }
        return false;
    }

    /** Kann man hier stehen – fester Boden, kein Wasser, keine Lava, zwei Blöcke Luft? */
    static boolean standable(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.isFaceSturdy(level, pos.below(), Direction.UP) && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.below()).isEmpty()
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        // der eigene Herr trifft ihn nicht (auch nicht mit Pfeilen oder dem Schwung des Schwerts)
        if (this.employer != null && source.getEntity() instanceof Player player && this.employer.equals(player.getUUID())) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level && this.employer != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(this.employer);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("traveler.kingdomsatwar.hire.fallen", this.getName()).withStyle(ChatFormatting.RED));
            }
        }
        super.die(source);
    }

    // =====================================================================================
    // Erzählen und Handeln
    // =====================================================================================

    /** „Name: »Satz«“ – wie bei den Dorfbewohnern. */
    static Component says(TravelerEntity traveler, Component line) {
        return Component.translatable("message.kingdomsatwar.villager.says", traveler.title().copy().withStyle(ChatFormatting.GOLD),
                line.copy().withStyle(ChatFormatting.WHITE));
    }

    /** Was er erzählt (beim ersten Gespräch erfährt man es; danach bleibt es dasselbe). */
    public @Nullable Component news() {
        return this.news;
    }

    /** Wohin die Karte führt, die er zeichnen kann – oder {@code null}: Er weiß von keinem Ort. */
    public @Nullable BlockPos newsTarget() {
        return this.newsTarget;
    }

    /** Der Name des Orts (für die Karte). */
    public @Nullable Component newsPlace() {
        return this.newsPlace;
    }

    /** Erinnert sich an das, was er erzählt (die Suche nach dem Ort läuft nur einmal). */
    public void learn(TravelerNews.News found) {
        this.newsKnown = true;
        this.news = found.line();
        this.newsTarget = found.target();
        this.newsPlace = found.place();
    }

    public boolean knowsNews() {
        return this.newsKnown;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.NAME_TAG) || held.is(Items.LEAD) || !this.isAlive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            if (hand == InteractionHand.MAIN_HAND) {
                player.awardStat(Stats.TALKED_TO_VILLAGER);
            }
            if (this.isSleeping()) {
                server.sendOverlayMessage(Component.translatable("traveler.kingdomsatwar.asleep", this.getName()).withStyle(ChatFormatting.GRAY));
                return InteractionResult.SUCCESS;
            }
            if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.shunned(player)) {
                server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.merchant.vampire", this.getName())
                        .withStyle(ChatFormatting.DARK_RED));
                this.playSound(ModSounds.humanNo(this.isFeminine()), 1.0f, this.getVoicePitch());
                return InteractionResult.SUCCESS;
            }
            this.getLookControl().setLookAt(player, 30.0f, 30.0f);
            if (!this.newsKnown) {
                this.learn(TravelerNews.find(server.level(), this, server));
            }
            if (this.news != null) {
                server.sendSystemMessage(says(this, this.news));
            }
            // die Begrüßung („hm?“ mit eigener Stimme) spielt Trading.open
            Trading.open(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canTrade() {
        return !this.isSleeping();
    }

    @Override
    public List<Trading.Offer> baseOffers() {
        List<Trading.Offer> offers = new ArrayList<>();
        if (this.newsTarget != null && this.newsPlace != null) {
            ItemStack shown = new ItemStack(Items.FILLED_MAP);
            shown.set(net.minecraft.core.component.DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.map.rumor", this.newsPlace));
            offers.add(Trading.Offer.special(RUMOR_MAP, shown, switch (this.kind()) {
                case MERCHANT -> 40;
                default -> 30;
            }));
        }
        if (this.kind() == Kind.MERCENARY) {
            ItemStack shown = new ItemStack(Items.IRON_SWORD);
            shown.set(net.minecraft.core.component.DataComponents.ITEM_NAME, Component.translatable("traveler.kingdomsatwar.hire.offer"));
            shown.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                    Component.translatable("traveler.kingdomsatwar.hire.lore.1").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)),
                    Component.translatable("traveler.kingdomsatwar.hire.lore.2").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)))));
            // (das Schwert ist nur das Bild des Angebots: seine Werte gehören nicht in den Hinweis)
            shown.set(net.minecraft.core.component.DataComponents.TOOLTIP_DISPLAY, net.minecraft.world.item.component.TooltipDisplay.DEFAULT
                    .withHidden(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, true));
            offers.add(Trading.Offer.special(HIRE_OFFER, shown, HIRE_PRICE));
        }
        offers.addAll(VillageTrades.innTraveler(this.kind().id(), this.registryAccess(), this.tradeSeed));
        return offers;
    }

    @Override
    public int tradesUsed() {
        return this.tradesUsed;
    }

    @Override
    public long closedUntil() {
        return this.closedUntil;
    }

    @Override
    public boolean isClosed() {
        if (this.closedUntil > 0 && System.currentTimeMillis() >= this.closedUntil) {
            this.closedUntil = 0;
            this.tradesUsed = 0;
        }
        return this.closedUntil > 0;
    }

    @Override
    public void recordTrade(int limit, long pauseMillis) {
        this.tradesUsed++;
        if (this.tradesUsed >= limit) {
            this.closedUntil = System.currentTimeMillis() + pauseMillis;
        }
    }

    @Override
    public @Nullable Player getCustomer() {
        return this.customer;
    }

    @Override
    public void setCustomer(@Nullable Player customer) {
        this.customer = customer;
        this.customerTicks = customer == null ? 0 : 400;
    }

    @Override
    public String skinTexture() {
        return this.texture().toString();
    }

    @Override
    public String professionKey() {
        return "entity.kingdomsatwar.traveler." + this.kind().id() + (this.isFeminine() ? ".female" : "");
    }

    @Override
    public Component traderName() {
        return this.getName();
    }

    // =====================================================================================
    // Was er tut
    // =====================================================================================

    /** Solange ein Spieler mit ihm handelt, bleibt er stehen und schaut ihn an. */
    final class ServeGoal extends Goal {
        ServeGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return TravelerEntity.this.customer != null && !TravelerEntity.this.isSleeping() && TravelerEntity.this.getTarget() == null;
        }

        @Override
        public void start() {
            TravelerEntity.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            Player customer = TravelerEntity.this.customer;
            if (customer != null) {
                TravelerEntity.this.getLookControl().setLookAt(customer, 30.0f, 30.0f);
            }
        }
    }

    /** Nachts ins Gästebett; morgens steht er wieder auf. Findet er keinen Weg hinein, geht er hin, sobald es niemand sieht. */
    final class SleepGoal extends Goal {
        private int repath;
        private int stuck;
        private double lastDist;

        SleepGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            TravelerEntity t = TravelerEntity.this;
            return t.night() && !t.isEmployed() && !t.leaving && t.customer == null && t.bedState() != null;
        }

        @Override
        public boolean canContinueToUse() {
            TravelerEntity t = TravelerEntity.this;
            return t.night() && !t.isEmployed() && !t.leaving && t.bedState() != null;
        }

        @Override
        public void start() {
            this.repath = 0;
            this.stuck = 0;
            this.lastDist = Double.MAX_VALUE;
        }

        @Override
        public void tick() {
            TravelerEntity t = TravelerEntity.this;
            BlockState state = t.bedState();
            if (t.isSleeping() || state == null || t.bed == null) {
                return;
            }
            Vec3 spot = AbstractBedBlock.findStandUpPosition(t.getType(), t.level(), t.bed, state.getValue(BedBlock.FACING), t.getYRot())
                    .orElse(Vec3.atBottomCenterOf(t.bed.above()));
            double dist = t.position().distanceTo(spot);
            if (dist < 1.4) {
                t.getNavigation().stop();
                t.getLookControl().setLookAt(Vec3.atCenterOf(t.bed));
                if (!state.getValue(BedBlock.OCCUPIED) && !io.github.sirschrolli.kingdomsatwar.sky.BloodMoon.sleepless(t.level())) {
                    t.startSleeping(t.bed);
                }
                return;
            }
            if (--this.repath <= 0) {
                this.repath = 30;
                t.getNavigation().moveTo(spot.x, spot.y, spot.z, 0.6);
            }
            if (dist < this.lastDist - 0.5) {
                this.lastDist = dist;
                this.stuck = 0;
            } else if (++this.stuck > 400 && dist < 48.0 && !seen(t, spot)) {
                t.teleportTo(spot.x, spot.y, spot.z);
                this.stuck = 0;
            }
        }

        @Override
        public void stop() {
            if (TravelerEntity.this.isSleeping()) {
                TravelerEntity.this.stopSleeping();
            }
        }
    }

    /** Abends (und morgens bis zum Aufbruch) bleibt er in der Schankstube beim Gästebuch. */
    final class InnGoal extends Goal {
        private int repath;
        private int stuck;
        private double lastDist;

        InnGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        private double distSqr() {
            BlockPos register = TravelerEntity.this.register;
            return register == null ? 0.0 : TravelerEntity.this.distanceToSqr(Vec3.atBottomCenterOf(register));
        }

        @Override
        public boolean canUse() {
            TravelerEntity t = TravelerEntity.this;
            return t.register != null && !t.leaving && !t.isEmployed() && !t.isSleeping() && t.customer == null
                    && this.distSqr() > HOME_RADIUS * HOME_RADIUS;
        }

        @Override
        public boolean canContinueToUse() {
            TravelerEntity t = TravelerEntity.this;
            return t.register != null && !t.leaving && !t.isEmployed() && !t.isSleeping() && this.distSqr() > 3.0 * 3.0;
        }

        @Override
        public void start() {
            this.repath = 0;
            this.stuck = 0;
            this.lastDist = Double.MAX_VALUE;
        }

        @Override
        public void tick() {
            TravelerEntity t = TravelerEntity.this;
            BlockPos register = t.register;
            if (register == null) {
                return;
            }
            if (--this.repath <= 0) {
                this.repath = 40;
                t.getNavigation().moveTo(register.getX() + 0.5, register.getY(), register.getZ() + 0.5, 0.55);
            }
            double dist = Math.sqrt(this.distSqr());
            if (dist < this.lastDist - 0.5) {
                this.lastDist = dist;
                this.stuck = 0;
            } else if (++this.stuck > 600 && !t.seen()) {
                // findet er keinen Weg hinein (etwa weil jemand gebaut hat), steht er bald drinnen – ungesehen
                BlockPos spot = Travelers.standNear(t.level(), register);
                if (spot != null && !seen(t, Vec3.atBottomCenterOf(spot))) {
                    t.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                }
                this.stuck = 0;
            }
        }

        @Override
        public void stop() {
            TravelerEntity.this.getNavigation().stop();
        }
    }

    /** Seit 2.0: Ist in der Schankstube ein Stuhl frei, setzt er sich eine Weile, trinkt und isst. */
    final class SitGoal extends Goal {
        SitGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean idle() {
            TravelerEntity t = TravelerEntity.this;
            return t.register != null && !t.leaving && !t.isEmployed() && !t.isSleeping() && t.customer == null;
        }

        @Override
        public boolean canUse() {
            TravelerEntity t = TravelerEntity.this;
            BlockPos register = t.register;
            if (!this.idle() || register == null || t.getRandom().nextInt(160) != 0) {
                return false;
            }
            return t.seating.choose(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(register.offset(-HOME_RADIUS, -1, -HOME_RADIUS), register.offset(HOME_RADIUS, 2, HOME_RADIUS)),
                    pos -> !t.level().canSeeSky(pos.above()));
        }

        @Override
        public boolean canContinueToUse() {
            return this.idle() && TravelerEntity.this.seating.busy();
        }

        @Override
        public void tick() {
            TravelerEntity.this.seating.tick();
        }

        @Override
        public void stop() {
            TravelerEntity.this.seating.rise();
        }
    }

    /** Am Morgen: die Straße hinunter, fort von der Herberge. */
    final class LeaveGoal extends Goal {
        private @Nullable Vec3 target;
        private int repath;

        LeaveGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return TravelerEntity.this.leaving && !TravelerEntity.this.isEmployed() && !TravelerEntity.this.isSleeping()
                    && TravelerEntity.this.customer == null;
        }

        @Override
        public void start() {
            this.target = this.farAway();
            this.repath = 0;
        }

        private Vec3 farAway() {
            TravelerEntity t = TravelerEntity.this;
            BlockPos from = t.register != null ? t.register : t.blockPosition();
            double angle = t.random.nextDouble() * Math.PI * 2.0;
            int x = from.getX() + (int) Math.round(Math.cos(angle) * 40.0);
            int z = from.getZ() + (int) Math.round(Math.sin(angle) * 40.0);
            int y = t.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            return new Vec3(x + 0.5, y, z + 0.5);
        }

        @Override
        public void tick() {
            TravelerEntity t = TravelerEntity.this;
            if (this.target == null || t.position().distanceToSqr(this.target) < 3.0 * 3.0) {
                this.target = this.farAway();
                this.repath = 0;
            }
            if (--this.repath <= 0) {
                this.repath = 40;
                t.getNavigation().moveTo(this.target.x, this.target.y, this.target.z, 0.55);
            }
        }

        @Override
        public void stop() {
            TravelerEntity.this.getNavigation().stop();
        }
    }

    /** Der angeworbene Söldner folgt seinem Herrn; wer zu weit zurückfällt, steht gleich wieder neben ihm. */
    final class FollowGoal extends Goal {
        private int repath;

        FollowGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            ServerPlayer employer = TravelerEntity.this.employer();
            return employer != null && TravelerEntity.this.getTarget() == null && TravelerEntity.this.distanceToSqr(employer) > 4.0 * 4.0;
        }

        @Override
        public boolean canContinueToUse() {
            ServerPlayer employer = TravelerEntity.this.employer();
            return employer != null && TravelerEntity.this.getTarget() == null && TravelerEntity.this.distanceToSqr(employer) > 2.5 * 2.5;
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void tick() {
            TravelerEntity t = TravelerEntity.this;
            ServerPlayer employer = t.employer();
            if (employer == null) {
                return;
            }
            t.getLookControl().setLookAt(employer, 10.0f, (float) t.getMaxHeadXRot());
            if (t.distanceToSqr(employer) > 24.0 * 24.0 && t.teleportNear(employer)) {
                return;
            }
            if (--this.repath <= 0) {
                this.repath = 10;
                t.getNavigation().moveTo(employer, 0.75);
            }
        }

        @Override
        public void stop() {
            TravelerEntity.this.getNavigation().stop();
        }
    }

    /** Der angeworbene Söldner nimmt sich vor, wer seinen Herrn bedroht. */
    final class GuardGoal extends TargetGoal {
        private @Nullable LivingEntity candidate;

        GuardGoal() {
            super(TravelerEntity.this, false);
            this.setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            ServerPlayer employer = TravelerEntity.this.employer();
            if (employer == null || TravelerEntity.this.tickCount % 10 != 0) {
                return false;
            }
            this.candidate = TravelerEntity.this.pickFoe(employer);
            return this.candidate != null;
        }

        @Override
        public boolean canContinueToUse() {
            return TravelerEntity.this.isEmployed() && super.canContinueToUse();
        }

        @Override
        public void start() {
            this.mob.setTarget(this.candidate);
            super.start();
        }
    }

    // =====================================================================================
    // Bleibt, bis er weiterzieht
    // =====================================================================================

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.human(this.isFeminine()).hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.human(this.isFeminine()).death().get();
    }

    @Override
    public boolean feminineVoice() {
        return this.isFeminine();
    }

    /** Seit 4.0.4 eigene Menschenstimmen; jeder Reisende hat seine Stimmlage. */
    @Override
    public float getVoicePitch() {
        return 0.94f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Kind", this.kind().ordinal());
        output.putInt("Variant", this.getVariant());
        output.putString("PersonName", this.personName);
        output.storeNullable("Register", BlockPos.CODEC, this.register);
        output.storeNullable("Bed", BlockPos.CODEC, this.bed);
        output.putLong("Departure", this.departure);
        output.putBoolean("Leaving", this.leaving);
        output.putBoolean("NewsKnown", this.newsKnown);
        output.storeNullable("News", ComponentSerialization.CODEC, this.news);
        output.storeNullable("NewsTarget", BlockPos.CODEC, this.newsTarget);
        output.storeNullable("NewsPlace", ComponentSerialization.CODEC, this.newsPlace);
        output.storeNullable("Employer", UUIDUtil.CODEC, this.employer);
        output.putLong("ServiceUntil", this.serviceUntil);
        output.putLong("TradeSeed", this.tradeSeed);
        output.putInt("TradesUsed", this.tradesUsed);
        output.putLong("ClosedUntil", this.closedUntil);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_KIND, (byte) Kind.byIndex(input.getIntOr("Kind", 0)).ordinal());
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(input.getIntOr("Variant", 0), 0, VARIANTS - 1));
        this.personName = input.getStringOr("PersonName", "");
        this.register = input.read("Register", BlockPos.CODEC).orElse(null);
        this.bed = input.read("Bed", BlockPos.CODEC).orElse(null);
        this.departure = input.getLongOr("Departure", 0L);
        this.leaving = input.getBooleanOr("Leaving", false);
        this.newsKnown = input.getBooleanOr("NewsKnown", false);
        this.news = input.read("News", ComponentSerialization.CODEC).orElse(null);
        this.newsTarget = input.read("NewsTarget", BlockPos.CODEC).orElse(null);
        this.newsPlace = input.read("NewsPlace", ComponentSerialization.CODEC).orElse(null);
        this.employer = input.read("Employer", UUIDUtil.CODEC).orElse(null);
        this.serviceUntil = input.getLongOr("ServiceUntil", 0L);
        this.tradeSeed = input.getLongOr("TradeSeed", 0L);
        this.tradesUsed = input.getIntOr("TradesUsed", 0);
        this.closedUntil = input.getLongOr("ClosedUntil", 0L);
        if (this.register != null && !this.leaving && this.employer == null) {
            this.setHomeTo(this.register, HOME_RADIUS);
        }
        if (!this.personName.isEmpty()) {
            this.updateName();
        }
    }
}
