package io.github.sirschrolli.kingdomsatwar.economy.citizen;

import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownLife;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Ein Bürger der Siedlung. Er wird am Stadtbanner mit Münzen angeheuert, wohnt in einem Bett der Siedlung, geht tagsüber
 * seinem Beruf nach (bauen, ernten, Holz fällen, Erz hauen, handeln) und schläft nachts. Händler, Schmied, Wirt und
 * Kartograf handeln mit Spielern; die Handelsgrenze läuft in Echtzeit ab.
 */
public class CitizenEntity extends PathfinderMob implements CoinTrader, io.github.sirschrolli.kingdomsatwar.court.ListenGoal.Listener, io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_PROFESSION = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.BYTE);
    /** Gerade bei der Arbeit (für die Haltung im Bild). */
    private static final EntityDataAccessor<Boolean> DATA_WORKING = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.BOOLEAN);
    /** Hungrig: heute keine Mahlzeit aus dem Lager bekommen – arbeitet und handelt nicht. */
    private static final EntityDataAccessor<Boolean> DATA_HUNGRY = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.BOOLEAN);
    /** Seit 3.0.4, der Aufstand: 0 – friedlich, 1 – im Aufstand, 2 – hat aufgegeben (sitzt mit erhobenen Händen). */
    private static final EntityDataAccessor<Byte> DATA_REBEL = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.BYTE);
    /**
     * Seit 1.0 Beta 13: worauf ein Baumeister gerade wartet (das Bild eines Baustoffs oder der kostbare Block; leer: auf
     * nichts) – schwebt über seinem Kopf, darunter „Fehlt: …“.
     */
    private static final EntityDataAccessor<ItemStack> DATA_LACKING = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.ITEM_STACK);
    /** Seit 1.0 Beta 17: was ihm fehlt ({@link Idle#icon}) – für das Bild über seinem Kopf. */
    private static final EntityDataAccessor<Byte> DATA_WOE = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.BYTE);
    /** Jubelt er gerade am Straßenrand (0: nein), und wie: hüpfen, klatschen, hoch winken, Blumen werfen. */
    private static final EntityDataAccessor<Byte> DATA_FESTIVE = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.BYTE);
    private static final java.util.List<String> FESTIVE = java.util.List.of("jubelt", "klatscht", "winkt_hoch", "wirft_blumen");
    public static final int CHEERS = FESTIVE.size();
    public static final int THROWS = CHEERS;
    /** So lange bleibt das Bild über dem Kopf stehen, wenn er nicht mehr nachfragt (er fragt alle fünf Sekunden). */
    private static final int LACKING_TICKS = 160;
    private int lackingTicks;
    /** Seit 1.0 Beta 13: hilft ihm, wenn er auf einem Weg hängen bleibt (nicht bei der Arbeit – die Berufe haben ihre eigene Hilfe). */
    private final io.github.sirschrolli.kingdomsatwar.entity.Unstuck unstuck = new io.github.sirschrolli.kingdomsatwar.entity.Unstuck();
    /** Gerade bei der Arbeit seines Berufs (vom Arbeitsziel gesetzt). */
    boolean onJob;
    /** So hart trifft ein Aufständischer (mit welchem Werkzeug auch immer). */
    public static final float REBEL_DAMAGE = 3.0f;
    // ---- der Tagesablauf (seit 1.0 Beta 13 wie in den Dörfern; Tageszeit 0 = 6 Uhr früh) ----
    /** Arbeitsbeginn am Morgen. */
    public static final long WORK_FROM = 500;
    /** Feierabend am Nachmittag (15 Uhr) – nur der Baumeister baut bis zum Abend ({@link #BUILDER_UNTIL}). */
    public static final long WORK_UNTIL = 9000;
    public static final long BUILDER_UNTIL = 11500;
    /** Nach der Arbeit trifft man sich am Banner; ab hier (17:30) geht es heim ins eigene Haus. */
    public static final long HOME_FROM = 11500;
    /** Ab hier (18:30) wird geschlafen, um {@link #WAKE} (5:30) aufgestanden. */
    public static final long SLEEP_FROM = 12500;
    public static final long WAKE = 23500;
    /** Bei so viel Gesundheit (Anteil) gibt ein Aufständischer auf, statt zu fallen. */
    private static final float SURRENDER_AT = 0.3f;

    /** Waren, die der Bürger bei sich trägt, bis er sie in die Truhe seiner Werkstatt bringt. */
    private final SimpleContainer carried = new SimpleContainer(12);
    /** Baustoffe, die der Baumeister aus dem Lager geholt hat (Einheiten je {@link Material}). */
    private final int[] stock = new int[Material.values().length];
    /** Der Tag (seit Weltbeginn), an dem der Bürger zuletzt abends ins Lager gebracht hat. */
    private long deliveredDay = -1;
    /** Tag (seit Weltbeginn) der letzten Mahlzeit ({@link Long#MIN_VALUE}: noch nie – dann kommt er satt an). */
    private long fedDay = Long.MIN_VALUE;
    private @Nullable UUID townId;
    private @Nullable BlockPos bed;
    private @Nullable BlockPos work;
    /** Handel: wie oft seit der letzten Pause gehandelt wurde und bis wann (Echtzeit, ms) der Laden zu ist. */
    private int tradesUsed;
    private long closedUntil;
    /** Spieler, der gerade das Handelsfenster offen hat (der Bürger bleibt dann stehen und schaut ihn an). */
    private @Nullable Player customer;
    private int customerTicks;
    /** Seit 1.0 Beta 17: was ihn bei der Arbeit gerade aufhält (setzt sein Beruf; siehe {@link #idle()}). Nicht gespeichert. */
    private Idle idle = Idle.NONE;
    /** Kam er aus einer gespeicherten Welt (dann muss ihn die Siedlung kennen – siehe {@link TownManager#settleIn})? */
    private boolean saved;

    public CitizenEntity(EntityType<? extends CitizenEntity> type, Level level) {
        super(type, level);
        if (this.navigation instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
        // Die Sichtweite ist bei jedem Wesen etwas anders: Wer schlecht sieht, fände sonst weite Wege durchs Haus nicht.
        this.navigation.setRequiredPathLength(56.0f);
        this.setPersistenceRequired();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
    }

    /** Seit 1.0 Beta 13: zu Fuß auch durch Zauntore (die er öffnet und hinter sich schließt). */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new io.github.sirschrolli.kingdomsatwar.entity.FenceGates.Navigation(this, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, REBEL_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // seit 3.0.4: im Aufstand – aufgeben, zuschlagen, sich auf dem Platz zusammenrotten (verdrängt alles andere)
        this.goalSelector.addGoal(0, new RebelGoals.Yielded(this));
        this.goalSelector.addGoal(0, new RebelGoals.Strike(this));
        this.goalSelector.addGoal(0, new RebelGoals.Riot(this));
        this.targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this,
                net.minecraft.world.entity.LivingEntity.class, 5, true, false,
                (target, level) -> this.isRebel() && io.github.sirschrolli.kingdomsatwar.war.Reign.oppressor(level.getServer(), this, target)));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.3) {
            @Override
            public boolean canUse() {
                return CitizenEntity.this.rebelState() == 0 && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new CitizenGoals.Flee(this));
        this.goalSelector.addGoal(2, new CitizenGoals.Sleep(this));
        // seit 1.0 Beta 17: bei Alarm heim in Sicherheit
        this.goalSelector.addGoal(2, new CitizenGoals.Hide(this));
        // seit 2.0, Teil 10: am Straßenrand, wenn der Herr im Triumph einzieht
        this.goalSelector.addGoal(3, new io.github.sirschrolli.kingdomsatwar.war.honour.SpectateGoal(this));
        this.goalSelector.addGoal(3, new io.github.sirschrolli.kingdomsatwar.court.ListenGoal<>(this, 0.95));
        this.goalSelector.addGoal(3, new CitizenGoals.Serve(this));
        // seit 2.3: zum Marktstand eines Spielers, wenn der ihn als Kunden ruft
        this.goalSelector.addGoal(3, new io.github.sirschrolli.kingdomsatwar.trade.MarketVisitGoal(this, 0.6));
        // seit 2.0: am Markttag zu den Buden am Banner
        this.goalSelector.addGoal(3, new io.github.sirschrolli.kingdomsatwar.festival.fair.BrowseGoal<>(this, 0.6));
        this.goalSelector.addGoal(4, new CitizenGoals.Work(this));
        this.goalSelector.addGoal(5, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(5, new io.github.sirschrolli.kingdomsatwar.entity.FenceGates.OpenGoal(this));
        // seit 1.0 Beta 13: nach der Arbeit treffen sich die Bürger am Banner
        this.goalSelector.addGoal(5, new CitizenGoals.Gather(this));
        this.goalSelector.addGoal(6, new CitizenGoals.StayInTown(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0f));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, CitizenEntity.class, 6.0f, 0.04f));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Daten
    // =====================================================================================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PROFESSION, (byte) 0);
        builder.define(DATA_VARIANT, (byte) 0);
        builder.define(DATA_WORKING, false);
        builder.define(DATA_HUNGRY, false);
        builder.define(DATA_REBEL, (byte) 0);
        builder.define(DATA_LACKING, ItemStack.EMPTY);
        builder.define(DATA_WOE, (byte) 0);
        builder.define(DATA_FESTIVE, (byte) 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Profession", this.getProfession().id());
        output.putInt("Variant", this.getVariant());
        if (this.townId != null) {
            output.store("Town", UUIDUtil.CODEC, this.townId);
        }
        if (this.bed != null) {
            output.store("Bed", BlockPos.CODEC, this.bed);
        }
        if (this.work != null) {
            output.store("Work", BlockPos.CODEC, this.work);
        }
        output.putInt("TradesUsed", this.tradesUsed);
        output.putLong("ClosedUntil", this.closedUntil);
        this.carried.storeAsItemList(output.list("Carried", ItemStack.OPTIONAL_CODEC));
        output.putIntArray("Stock", this.stock.clone());
        output.putLong("DeliveredDay", this.deliveredDay);
        output.putLong("FedDay", this.fedDay);
        output.putBoolean("Hungry", this.isHungry());
        if (this.rebelState() != 0) {
            output.putInt("Rebel", this.rebelState());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        Profession profession = Profession.BUILDER;
        String id = input.getStringOr("Profession", "builder");
        for (Profession p : Profession.values()) {
            if (p.id().equals(id)) {
                profession = p;
            }
        }
        this.setProfession(profession);
        this.setVariant(input.getIntOr("Variant", 0));
        this.townId = input.read("Town", UUIDUtil.CODEC).orElse(null);
        this.bed = input.read("Bed", BlockPos.CODEC).orElse(null);
        this.work = input.read("Work", BlockPos.CODEC).orElse(null);
        this.tradesUsed = input.getIntOr("TradesUsed", 0);
        this.closedUntil = input.getLongOr("ClosedUntil", 0L);
        this.carried.fromItemList(input.listOrEmpty("Carried", ItemStack.OPTIONAL_CODEC));
        int[] stock = input.getIntArray("Stock").orElse(new int[0]);
        for (int i = 0; i < this.stock.length; i++) {
            this.stock[i] = i < stock.length ? Math.max(0, stock[i]) : 0;
        }
        this.deliveredDay = input.getLongOr("DeliveredDay", -1L);
        this.fedDay = input.getLongOr("FedDay", Long.MIN_VALUE);
        this.entityData.set(DATA_HUNGRY, input.getBooleanOr("Hungry", false));
        this.entityData.set(DATA_REBEL, (byte) Mth.clamp(input.getIntOr("Rebel", 0), 0, 2));
        this.saved = this.townId != null;
    }

    /** Wie viele Einheiten eines Baustoffs der Bürger bei sich hat. */
    public int stock(Material material) {
        return this.stock[material.ordinal()];
    }

    public void addStock(Material material, int units) {
        this.stock[material.ordinal()] = Math.max(0, this.stock[material.ordinal()] + units);
    }

    long deliveredDay() {
        return this.deliveredDay;
    }

    void setDeliveredDay(long day) {
        this.deliveredDay = day;
    }

    public Profession getProfession() {
        return Profession.values()[Mth.clamp(this.entityData.get(DATA_PROFESSION), 0, Profession.values().length - 1)];
    }

    public void setProfession(Profession profession) {
        this.entityData.set(DATA_PROFESSION, (byte) profession.ordinal());
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, 7));
    }

    /** Die letzte Gesichtsvariante jedes Berufs ist eine Frau. */
    public boolean isFeminine() {
        return this.getVariant() == this.getProfession().variants() - 1;
    }

    @Override
    public boolean listens() {
        return !this.isSleeping() && this.isAlive() && this.rebelState() == 0 && this.getTarget() == null;
    }

    @Override
    public void festive(int kind) {
        this.entityData.set(DATA_FESTIVE, (byte) Mth.clamp(kind, 0, CHEERS));
    }

    @Override
    public int festive() {
        return this.entityData.get(DATA_FESTIVE);
    }

    @Override
    public @Nullable String posture() {
        int kind = this.festive();
        return kind == 0 ? null : FESTIVE.get(kind - 1);
    }

    @Override
    public boolean isWorking() {
        return this.entityData.get(DATA_WORKING);
    }

    @Override
    public String trade() {
        return this.getProfession().id();
    }

    @Override
    public ItemStack tradeItem() {
        return this.getProfession().workItem();
    }

    /** Ein Platz zum Sitzen am Feierabend, und was er dabei isst oder trinkt. */
    private final io.github.sirschrolli.kingdomsatwar.entity.villager.Seating seating = new io.github.sirschrolli.kingdomsatwar.entity.villager.Seating(this);
    private ItemStack treat = ItemStack.EMPTY;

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
        this.treat = stack;
    }

    /** Heute noch nichts gegessen, weil das Lager leer war? Dann arbeitet und handelt der Bürger nicht. */
    public boolean isHungry() {
        return this.entityData.get(DATA_HUNGRY);
    }

    public long fedDay() {
        return this.fedDay;
    }

    /** Worauf der Baumeister gerade wartet (leer: auf nichts) – das Bild über seinem Kopf. */
    public ItemStack lacking() {
        return this.entityData.get(DATA_LACKING);
    }

    /** Der Baumeister wartet auf {@code icon}: über dem Kopf zeigen, bis er es bekommt (oder eine Weile nicht mehr fragt). */
    public void showLacking(ItemStack icon) {
        if (!ItemStack.isSameItem(this.lacking(), icon)) {
            this.entityData.set(DATA_LACKING, icon.copyWithCount(1));
        }
        this.lackingTicks = LACKING_TICKS;
    }

    /** Er hat, was er brauchte: das Bild über dem Kopf verschwindet. */
    public void clearLacking() {
        this.lackingTicks = 0;
        if (!this.lacking().isEmpty()) {
            this.entityData.set(DATA_LACKING, ItemStack.EMPTY);
        }
    }

    // =====================================================================================
    // Aufstand (seit 3.0.4)
    // =====================================================================================

    /** 0 – friedlich, 1 – im Aufstand, 2 – hat aufgegeben. */
    public int rebelState() {
        return this.entityData.get(DATA_REBEL);
    }

    /** Im Aufstand (kämpft noch)? */
    public boolean isRebel() {
        return this.rebelState() == 1;
    }

    /** Hat im Aufstand aufgegeben und wartet, bis es vorbei ist? */
    public boolean hasSurrendered() {
        return this.rebelState() == 2;
    }

    /** Der Bürger erhebt sich: Er lässt alles liegen und greift zu Werkzeug oder Fackel. */
    public void rise() {
        if (this.isSleeping()) {
            this.stopSleeping();
        }
        this.setWorking(false);
        this.customer = null;
        this.navigation.stop();
        this.entityData.set(DATA_REBEL, (byte) 1);
        this.setItemSlot(EquipmentSlot.MAINHAND, this.rebelWeapon());
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 2.1, this.getZ(), 3, 0.3, 0.1, 0.3, 0.0);
        }
    }

    /** Der Aufstand ist vorbei: Der Bürger steht auf, legt die Waffe weg und kommt wieder zu Kräften. */
    public void calm() {
        this.entityData.set(DATA_REBEL, (byte) 0);
        this.setTarget(null);
        this.navigation.stop();
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        this.setHealth(this.getMaxHealth());
    }

    /**
     * Besiegt: Der Aufständische setzt sich, hebt die Hände und bittet um Gnade. Wer ihn bedrängt hat, lässt von ihm ab; der Herr und
     * seine Leute können ihm nichts mehr tun.
     */
    private void surrender(ServerLevel level, net.minecraft.world.entity.@Nullable Entity by) {
        this.entityData.set(DATA_REBEL, (byte) 2);
        this.setTarget(null);
        this.navigation.stop();
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(32.0), m -> m.getTarget() == this)) {
            mob.setTarget(null);
        }
        level.playSound(null, this.blockPosition(), ModSounds.humanNo(this.isFeminine()), this.getSoundSource(), 1.0f, this.getVoicePitch());
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 0.6, this.getZ(), 6, 0.3, 0.2, 0.3, 0.01);
        io.github.sirschrolli.kingdomsatwar.war.Reign.rebelDown(level, this, by);
    }

    /**
     * Womit er sich erhebt: Bauer, Holzfäller, Bergmann und Baumeister mit ihrem Werkzeug, der Schmied mit dem Hammer, der Glasbläser
     * mit seiner glühenden Pfeife, die anderen mit einer Fackel.
     */
    public ItemStack rebelWeapon() {
        return switch (this.getProfession()) {
            case BUILDER, FARMER, LUMBERJACK, MINER, SMITH, GLASSBLOWER -> this.getProfession().workItem();
            default -> new ItemStack(Items.TORCH);
        };
    }

    /** Wer im Aufstand zuschlägt, trifft immer gleich hart – das Werkzeug ist keine Kriegswaffe. */
    @Override
    public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
        DamageSource source = this.damageSources().mobAttack(this);
        boolean hurt = target.hurtServer(level, source, REBEL_DAMAGE);
        if (hurt) {
            this.setLastHurtMob(target);
            if (this.getMainHandItem().is(Items.TORCH) && this.random.nextInt(4) == 0) {
                target.igniteForSeconds(2.0f);
            }
        }
        return hurt;
    }

    /**
     * Die Mahlzeit des Tages: Am Morgen eines neuen Tages (sobald er wach ist) nimmt der Bürger eine Mahlzeit aus dem
     * Lager der Siedlung. Ist dort nicht genug, bleibt er hungrig und schaut immer wieder nach, ob jemand Essen gebracht
     * hat. Neue Bürger kommen satt an.
     */
    public void mealTick(ServerLevel level) {
        Town town = this.town();
        if (town == null) {
            return;
        }
        long day = Math.floorDiv(level.getOverworldClockTime(), 24000L);
        if (this.fedDay == Long.MIN_VALUE || this.fedDay > day) {
            this.fedDay = day;   // neu – oder die Zeit wurde zurückgestellt
        }
        if (this.fedDay >= day) {
            if (this.isHungry()) {
                this.entityData.set(DATA_HUNGRY, false);
            }
            return;
        }
        if (this.isSleeping()) {
            return;
        }
        // seit 1.0 Beta 17: Kocht der Wirt für alle, reicht das Essen länger
        int meal = TownLife.meal(town);
        if (TownFood.pantry(level, town) >= meal && TownFood.take(level, town, meal) >= meal) {
            town.life().eaten(day, meal);
            this.fedDay = day;
            this.entityData.set(DATA_HUNGRY, false);
            this.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT.value(), 0.6f, 1.0f);
            level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM,
                    Items.BREAD), this.getX(), this.getEyeY() - 0.2, this.getZ(), 6, 0.15, 0.1, 0.15, 0.03);
        } else if (!this.isHungry()) {
            this.entityData.set(DATA_HUNGRY, true);
        }
    }

    /**
     * Wer verletzt ist, kommt wieder zu Kräften (seit 1.0 Beta 17 – vorher blieb ein Bürger, den ein Zombie erwischt hatte, für immer
     * angeschlagen und starb beim nächsten): im Bett schnell, sonst langsam, solange er satt ist und keine Gefahr droht. Alle fünf Sekunden.
     */
    private void recover() {
        if (this.getHealth() >= this.getMaxHealth() || this.rebelState() != 0) {
            return;
        }
        if (this.isSleeping()) {
            this.heal(1.0f);
        } else if (!this.isHungry() && this.tickCount - this.getLastHurtByMobTimestamp() > 200) {
            this.heal(0.25f);
        }
    }

    /** Für Tests: so tun, als hätte der Bürger am Tag {@code day} zuletzt gegessen. */
    public void setFedDay(long day) {
        this.fedDay = day;
    }

    public void setWorking(boolean working) {
        this.entityData.set(DATA_WORKING, working);
        if (working) {
            this.idle = Idle.NONE;
        }
    }

    // =====================================================================================
    // Warum er nicht arbeitet (seit 1.0 Beta 17)
    // =====================================================================================

    /**
     * Hält ihn der Hunger von der Arbeit ab? Der Bauer erntet auch mit leerem Magen – sonst käme nie wieder Essen ins Lager –, und der
     * Baumeister baut weiter, nur langsamer ({@link #HUNGRY_PACE}): Solange Baustoffe im Lager liegen, soll der Bau nie stillstehen.
     */
    boolean tooHungry() {
        return this.isHungry() && this.getProfession() != Profession.FARMER && this.getProfession() != Profession.BUILDER;
    }

    /** So schnell baut ein hungriger Baumeister (Anteil des üblichen Tempos). */
    static final float HUNGRY_PACE = 0.5f;

    /** Sein Beruf sagt, was ihn gerade aufhält ({@link Idle#NONE}: nichts). */
    void setIdle(Idle idle) {
        this.idle = idle;
    }

    /** Warum er gerade nicht arbeitet ({@link Idle#NONE}: Er arbeitet, oder nichts hält ihn auf). */
    public Idle idle() {
        if (!(this.level() instanceof ServerLevel level) || this.rebelState() != 0) {
            return Idle.NONE;
        }
        Town town = this.town();
        if (this.restTicks() > 0) {
            return Idle.WOUNDED;
        }
        if (town != null && TownLife.alarm(level, town)) {
            return Idle.ALARM;
        }
        if (this.tooHungry()) {
            return Idle.HUNGRY;
        }
        if (!CitizenGoals.workHours(this)) {
            return this.bed == null && CitizenGoals.bedtime(this) ? Idle.NO_BED : Idle.OFF;
        }
        if (this.work == null && this.getProfession().workplace() != null) {
            return Idle.NO_WORKPLACE;
        }
        if (this.getProfession() == Profession.BUILDER && town != null && town.projects().isEmpty()) {
            return Idle.NO_PROJECT;
        }
        return this.idle;
    }

    /** Was ihm fehlt – für das Bild über seinem Kopf (auch der hungrige Bauer, der trotzdem erntet, zeigt seinen Hunger). */
    public Idle woe() {
        return Idle.values()[Mth.clamp(this.entityData.get(DATA_WOE), 0, Idle.values().length - 1)];
    }

    private void updateWoe() {
        Idle woe = this.isSleeping() || this.rebelState() != 0 ? Idle.NONE : this.isHungry() ? Idle.HUNGRY : this.idle();
        this.entityData.set(DATA_WOE, (byte) (woe.icon().isEmpty() ? 0 : woe.ordinal()));
    }

    /** Ist er an seinem Arbeitsplatz (Händler, Wirt und Kartograf stehen hinter der Theke, ohne Werkzeug in der Hand)? */
    public boolean atWork() {
        return this.isWorking() || this.onJob && this.getProfession().trader();
    }

    public @Nullable UUID getTownId() {
        return this.townId;
    }

    public @Nullable BlockPos getBed() {
        return this.bed;
    }

    public @Nullable BlockPos getWork() {
        return this.work;
    }

    /** Wird von der Siedlung gesetzt, wenn der Bürger angeheuert wird oder ein Bett bzw. eine Werkstatt bekommt. */
    public void assign(UUID town, @Nullable BlockPos bed, @Nullable BlockPos work) {
        this.townId = town;
        this.bed = bed;
        this.work = work;
    }

    public SimpleContainer carried() {
        return this.carried;
    }

    /** Schwingt das Werkzeug (für alle Zuschauer sichtbar). */
    public void swingArm() {
        this.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
    }

    /** Die Siedlung des Bürgers (nur auf dem Server). */
    public @Nullable Town town() {
        if (this.townId == null || !(this.level() instanceof ServerLevel level)) {
            return null;
        }
        return Towns.of(level.getServer()).byId(this.townId);
    }

    // =====================================================================================
    // Handel
    // =====================================================================================

    @Override
    public boolean canTrade() {
        return this.getProfession().trader();
    }

    @Override
    public java.util.List<Trading.Offer> baseOffers() {
        java.util.List<Trading.Offer> offers = Trading.baseOffers(this.getProfession());
        // seit 1.0 Beta 11: der Wirt verkauft Rezeptkarten – die der Oberwelt und von jeder anderen Welt eine
        if (this.getProfession() == io.github.sirschrolli.kingdomsatwar.economy.town.Profession.INNKEEPER
                && this.level() instanceof net.minecraft.server.level.ServerLevel server) {
            offers = new java.util.ArrayList<>(offers);
            offers.addAll(Trading.recipeOffers(server.getServer(), io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.OVERWORLD,
                    io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.realms(), 30, 70));
        }
        return offers;
    }

    @Override
    public boolean givesFreely(Player player) {
        return Trading.free(player, this);
    }

    @Override
    public String skinTexture() {
        int variant = Math.min(this.getVariant(), this.getProfession().variants() - 1);
        return io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("textures/entity/citizen/" + this.getProfession().id() + "_" + (variant + 1) + ".png")
                .toString();
    }

    @Override
    public String professionKey() {
        return this.getProfession().translationKey();
    }

    @Override
    public Component traderName() {
        return this.getName();
    }

    @Override
    public int tradesUsed() {
        return this.tradesUsed;
    }

    @Override
    public long closedUntil() {
        return this.closedUntil;
    }

    /** Ist der Laden gerade geschlossen (Handelsgrenze erreicht, Pause läuft in Echtzeit)? */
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

    // =====================================================================================
    // Verhalten
    // =====================================================================================

    @Override
    public void aiStep() {
        super.aiStep();
        // (wer gerade stirbt, isst nicht mehr und trägt sich vor allem nicht wieder ein – sonst bliebe er für immer in den Büchern)
        if (this.level() instanceof ServerLevel mealLevel && (this.tickCount + this.getId()) % 100 == 0 && this.isAlive()) {
            this.mealTick(mealLevel);
            this.recover();
            Town town = this.town();
            if (town != null) {
                TownManager.settleIn(mealLevel, town, this, this.saved);
            }
        }
        if (!this.level().isClientSide()) {
            if (this.customer != null && (--this.customerTicks <= 0 || !this.customer.isAlive() || this.customer.distanceToSqr(this) > 64.0)) {
                this.customer = null;
            }
            // fragt der Baumeister nicht mehr nach dem fehlenden Baustoff (anderer Auftrag, Baustelle fort), verschwindet das Bild
            if (this.lackingTicks > 0 && --this.lackingTicks == 0) {
                this.clearLacking();
            }
            if ((this.tickCount + this.getId()) % 40 == 0) {
                this.updateWoe();
            }
            // seit 1.0 Beta 13: nicht an Kanten hängen bleiben
            this.unstuck.tick(this, this.onJob);
            // seit 3.0.4: Ist der Aufstand vorbei (oder die Siedlung fort), kommt der Bürger zur Ruhe
            if (this.rebelState() != 0 && (this.tickCount + this.getId()) % 40 == 0 && this.level() instanceof ServerLevel riotLevel
                    && io.github.sirschrolli.kingdomsatwar.war.Reign.rebelState(riotLevel.getServer(), this) == 0) {
                this.calm();
            }
            // Werkzeug in der Hand: bei der Arbeit das Werkzeug des Berufs, sonst leer (Händler immer leer); im Aufstand seine Waffe
            ItemStack want = this.isRebel() ? this.rebelWeapon() : this.isWorking() && this.rebelState() == 0 ? this.getProfession().workItem()
                    : this.rebelState() == 0 ? this.treat : ItemStack.EMPTY;
            if (!ItemStack.isSameItem(this.getMainHandItem(), want)) {
                this.setItemSlot(EquipmentSlot.MAINHAND, want.copy());
            }
            // eingemauert (z. B. von einer Baustelle)? Dann auf den nächsten freien Platz treten
            if (this.tickCount % 10 == 0 && this.isInWall() && this.level() instanceof ServerLevel level) {
                BlockPos spot = Jobs.standingSpot(level, this.blockPosition());
                if (spot == null) {
                    spot = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            this.blockPosition());
                }
                this.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            }
        }
    }

    /** Wer in einer Wand steckt, erstickt nicht (er tritt im nächsten Augenblick hinaus). */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || super.isInvulnerableTo(level, source);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.NAME_TAG)) {
            return super.mobInteract(player, hand);
        }
        if (this.isSleeping()) {
            if (!this.level().isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.citizen.sleeping", this.getName()).withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.SUCCESS;
        }
        if (this.rebelState() != 0) {
            if (!this.level().isClientSide()) {
                player.sendOverlayMessage(Component.translatable(this.isRebel() ? "message.kingdomsatwar.citizen.rebel"
                        : "message.kingdomsatwar.citizen.yielded", this.getName()).withStyle(this.isRebel() ? ChatFormatting.RED : ChatFormatting.GRAY));
            }
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (this.tooHungry()) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.kingdomsatwar.citizen.hungry", this.getName())
                        .withStyle(ChatFormatting.RED));
            } else if (this.getProfession().trader()) {
                Trading.open(serverPlayer, this);
            } else {
                serverPlayer.sendOverlayMessage(this.statusMessage());
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** „Hans, Bauer von Lindenau – bei der Arbeit“; seit 1.0 Beta 17 auch, was ihn aufhält („findet keinen Baum in der Nähe“). */
    public Component statusMessage() {
        Town town = this.town();
        Idle idle = this.idle();
        Component activity = idle != Idle.NONE && !this.isSleeping() && !this.isHungry() ? Component.translatable(idle.key())
                : Component.translatable("citizen.kingdomsatwar.activity." + (this.isSleeping() ? "sleeping"
                : this.isHungry() ? "hungry" : this.atWork() ? "working" : "idle"));
        return Component.translatable("message.kingdomsatwar.citizen.status", this.getName(),
                Component.translatable(this.getProfession().translationKey()),
                town == null ? Component.literal("–") : Component.literal(town.name()), activity).withStyle(ChatFormatting.GOLD);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isSleeping()) {
            this.stopSleeping();
        }
        // seit 3.0.4: Wer im Aufstand aufgegeben hat, dem tun der Herr und seine Leute nichts mehr – wer noch kämpft, gibt auf, statt zu fallen
        if (this.hasSurrendered() && io.github.sirschrolli.kingdomsatwar.war.Reign.byRulers(this, source.getEntity())) {
            return false;
        }
        if (this.isRebel() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            float floor = this.getMaxHealth() * SURRENDER_AT;
            if (this.getHealth() - damage <= floor) {
                super.hurtServer(level, source, Math.max(0.0f, this.getHealth() - floor));
                if (this.isAlive()) {
                    this.surrender(level, source.getEntity());
                }
                return true;
            }
        }
        boolean hurt = super.hurtServer(level, source, damage);
        // seit 1.0 Beta 17: Greift jemand einen Bürger an, schlägt die Siedlung Alarm
        if (hurt && source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker && attacker != this) {
            TownLife.raiseAlarm(level, this, attacker);
        }
        return hurt;
    }

    /** Seit 1.0 Beta 17: Was er bei sich trug (Ernte, Holz, Erz, Baustoffe), bleibt liegen, wenn er stirbt. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (ItemStack stack : TownManager.unload(this)) {
            this.spawnAtLocation(level, stack);
        }
    }

    /** So lange (Ticks) erholt sich, wer schwer verletzt entkommen ist. */
    static final int REST = 1200;
    /** Bis wann er sich erholt (Spielzeit; nicht gespeichert – nach einem Neustart ist er wieder auf den Beinen). */
    private long restUntil;
    private long rescueTold;

    /** Wie lange er sich noch erholt (Ticks, 0: gar nicht). */
    public int restTicks() {
        return (int) Math.max(0L, this.restUntil - this.level().getGameTime());
    }

    /**
     * Käme er hier mit dem Leben davon? Seit 1.0 Beta 17 sterben Bürger nicht mehr an Ungeheuern und Unfällen (vorher war der Baumeister nach
     * einer Begegnung mit einem Wiedergänger fort, und niemand baute mehr weiter). Wer in einem Krieg der Reiche, durch Banditen, einen
     * Spieler oder dessen Soldaten fällt, stirbt wie bisher.
     */
    private boolean escapes(DamageSource source) {
        net.minecraft.world.entity.Entity by = source.getEntity();
        return this.town() != null && this.rebelState() == 0 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (by == null || by instanceof net.minecraft.world.entity.monster.Enemy
                        && !(by instanceof io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity)
                        && !(by instanceof io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity));
    }

    /** Schwer verletzt rettet er sich nach Hause (ohne Bett: ans Banner), erholt sich dort und geht dann wieder an die Arbeit. */
    private void escape(ServerLevel level, DamageSource source) {
        this.setHealth(Math.max(1.0f, this.getMaxHealth() * 0.2f));
        this.clearFire();
        this.removeAllEffects();
        this.setAirSupply(this.getMaxAirSupply());
        this.resetFallDistance();
        this.stopRiding();
        this.getNavigation().stop();
        this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        long now = level.getGameTime();
        this.restUntil = now + REST;
        this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, REST, 0, false, false));
        Town town = this.town();
        BlockPos bedside = CitizenGoals.bedside(this);
        net.minecraft.world.phys.Vec3 home = bedside != null ? net.minecraft.world.phys.Vec3.atBottomCenterOf(bedside)
                : town != null && town.hasBanner() && town.dimension().equals(level.dimension()) && level.isLoaded(town.banner())
                        ? TownManager.besideBanner(level, town) : null;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 0.8, this.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        if (home != null) {
            this.teleportTo(home.x, home.y, home.z);
        }
        if (town != null && now - this.rescueTold > REST) {
            this.rescueTold = now;
            TownManager.tell(level, town, Component.translatable("message.kingdomsatwar.town.citizen_wounded", this.getName(),
                    Component.translatable(this.getProfession().translationKey())).withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel here && this.escapes(source)) {
            this.escape(here, source);
            return;
        }
        super.die(source);
        if (this.rebelState() != 0 && this.level() instanceof ServerLevel riotLevel) {
            io.github.sirschrolli.kingdomsatwar.war.Reign.rebelDown(riotLevel, this, null);
        }
        if (this.level() instanceof ServerLevel level) {
            TownManager.onCitizenDied(level, this, source);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.isDeadOrDying() && this.level() instanceof ServerLevel level) {
            TownManager.onCitizenDied(level, this, null);
        }
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** Seit 4.0.4 eigene Stimmen (Mann oder Frau) statt des „Uff“ des Spielers. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isSleeping() ? null : ModSounds.human(this.isFeminine()).ambient().get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 480;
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

    /** Jeder hat seine eigene Stimmlage (die Stimmen selbst sind schon Mann oder Frau). */
    @Override
    public float getVoicePitch() {
        return 0.94f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

}
