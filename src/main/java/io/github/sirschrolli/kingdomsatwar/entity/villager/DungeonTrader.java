package io.github.sirschrolli.kingdomsatwar.entity.villager;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMaps;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CoinTrader;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Dungeonhändler (seit 3.2.9): ein alter Gewölbegänger, der in jedem Dorf (außer den Vampirdörfern) an einem dunklen Stand am
 * Dorfplatz steht – schwarz-violettes Sonnensegel, Seelenlaternen, ein Schädel auf der Theke (siehe
 * {@link io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraders}). Er verkauft, was man in den Dungeons braucht, und das sehr
 * teuer: Karten zu Dungeons, durch deren Schlund noch niemand ging ({@link DungeonMaps}), Gewölbeschlüssel, die Schriftrolle der
 * Heimkehr, das Seelenglöckchen, den Kompass der Tiefe und das Fallenfinder-Amulett. Bezahlt wird mit Münzen ({@link Trading}), mit
 * Rabatt durch Ansehen und Ladenpause wie bei den Dorfbewohnern; Reichen gehört er nicht (kein Aufschlag im Krieg, kein Rabatt der
 * Händlerreiche). Er ist unverwundbar, bleibt bei seinem Stand und trägt eine Seelenlaterne.
 *
 * <p>Drei Gesichter: ein alter Haudegen mit Augenklappe und grauem Vollbart, ein hagerer Mann mit einer Narbe über dem Auge und eine
 * Händlerin.
 */
public class DungeonTrader extends PathfinderMob implements CoinTrader, Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(DungeonTrader.class, EntityDataSerializers.BYTE);

    /** Anzahl der Gesichter (das letzte ist eine Frau). */
    public static final int VARIANTS = 3;
    /** Wie weit er sich von seinem Platz hinter der Theke entfernt. */
    public static final int HOME_RADIUS = 1;
    /** Von hier wird er zurückgeholt (geschoben, gestoßen, durch eine Tür geirrt). */
    private static final double STRAY = 4.0;

    // ---- die Preise (in Bronze; ein Silber sind 9, ein Gold 81) – alles sehr teuer, seit 3.3.3 doppelt so teuer wie vorher (der Kompass
    // viermal so teuer)
    /** Eine Karte: 4 Gold (bis 3.3.2: 2). */
    public static final int MAP_PRICE = 324;
    /** Ein Gewölbeschlüssel: 8 Gold (bis 3.3.2: 4). */
    public static final int KEY_PRICE = 648;
    /** Die Schriftrolle der Heimkehr: 6 Gold (bis 3.3.2: 3). */
    public static final int SCROLL_PRICE = 486;
    /** Das Seelenglöckchen: 8 Gold (bis 3.3.2: 4). */
    public static final int CHIME_PRICE = 648;
    /** Der Kompass der Tiefe: 20 Gold (bis 3.3.2: 5). */
    public static final int COMPASS_PRICE = 1620;
    /** Das Fallenfinder-Amulett: 12 Gold (bis 3.3.2: 6). */
    public static final int AMULET_PRICE = 972;

    private String personName = "";
    private @Nullable BlockPos home;
    private int tradesUsed;
    private long closedUntil;
    private @Nullable Player customer;
    private int customerTicks;

    public DungeonTrader(EntityType<? extends DungeonTrader> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.45)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.7f));
        this.goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 0.5));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Aussehen und Name
    // =====================================================================================

    public int getVariant() {
        return Mth.clamp(this.entityData.get(DATA_VARIANT), 0, VARIANTS - 1);
    }

    @Override
    public String trade() {
        return "dungeon_trader";
    }

    @Override
    public boolean isFeminine() {
        return this.getVariant() == VARIANTS - 1;
    }

    public static Identifier texture(int variant) {
        return KingdomsAtWar.id("textures/entity/villager/dungeon_trader_" + (Mth.clamp(variant, 0, VARIANTS - 1) + 1) + ".png");
    }

    public Identifier texture() {
        return texture(this.getVariant());
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    /** Sein Name mit Titel („Dungeonhändler Konrad“). */
    public Component title() {
        return Component.translatable(this.isFeminine() ? "entity.kingdomsatwar.dungeon_trader.titled_female" : "entity.kingdomsatwar.dungeon_trader.titled",
                this.personName.isEmpty() ? "?" : this.personName);
    }

    /** Stellt ihn auf (Gesicht, Name, Platz hinter der Theke) – am Stand im Dorf oder aus dem Spawn-Ei. */
    public void setup(int variant, String name, BlockPos home) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, VARIANTS - 1));
        this.personName = name;
        this.home = home.immutable();
        this.setHomeTo(this.home, HOME_RADIUS);
        this.updateName();
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SOUL_LANTERN));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    private void updateName() {
        this.setCustomName(this.title().copy().withStyle(ChatFormatting.LIGHT_PURPLE));
        this.setCustomNameVisible(true);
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
    // Handel gegen Münzen
    // =====================================================================================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!this.isAlive() || held.is(Items.NAME_TAG) || held.is(Items.LEAD) || held.getItem() instanceof SpawnEggItem) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            if (hand == InteractionHand.MAIN_HAND) {
                player.awardStat(Stats.TALKED_TO_VILLAGER);
            }
            this.getLookControl().setLookAt(player, 30.0f, 30.0f);
            if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.shunned(player)) {
                // mit einem Vampir handelt er nicht – er weiß, was in den Grüften umgeht
                server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon_trader.vampire", this.getName())
                        .withStyle(ChatFormatting.DARK_RED));
                this.playSound(ModSounds.humanNo(this.isFeminine()), 1.0f, this.getVoicePitch());
                return InteractionResult.SUCCESS;
            }
            Trading.open(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canTrade() {
        return true;
    }

    /** Seine Waren: alles für die Dungeons, alles sehr teuer (die Karte entsteht erst beim Handel). */
    @Override
    public List<Trading.Offer> baseOffers() {
        return offers();
    }

    public static List<Trading.Offer> offers() {
        List<Trading.Offer> list = new ArrayList<>();
        list.add(Trading.Offer.special(DungeonMaps.OFFER, DungeonMaps.icon(), MAP_PRICE));
        list.add(Trading.Offer.buy(DungeonSpoils.VAULT_KEY.get(), 1, KEY_PRICE));
        list.add(Trading.Offer.buy(DungeonSpoils.RETURN_SCROLL.get(), 1, SCROLL_PRICE));
        list.add(Trading.Offer.buy(DungeonSpoils.SOUL_CHIME.get(), 1, CHIME_PRICE));
        list.add(Trading.Offer.buy(DungeonSpoils.DEPTH_COMPASS.get(), 1, COMPASS_PRICE));
        list.add(Trading.Offer.buy(AccessoryItems.get(Accessory.TRAP_FINDER_AMULET), 1, AMULET_PRICE));
        return list;
    }

    @Override
    public int tradesUsed() {
        return this.tradesUsed;
    }

    @Override
    public long closedUntil() {
        return this.closedUntil;
    }

    /** Nach der Pause öffnet er seinen Stand wieder. */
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

    /** Solange jemand handelt, schaut er ihn an. */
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
        return "villager.kingdomsatwar.profession.dungeon_trader" + (this.isFeminine() ? ".female" : "");
    }

    @Override
    public Component traderName() {
        return Component.literal(this.personName.isEmpty() ? "?" : this.personName);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            return;
        }
        if (this.customer != null) {
            this.getLookControl().setLookAt(this.customer, 30.0f, 30.0f);
            if (--this.customerTicks <= 0 || !this.customer.isAlive() || this.customer.distanceToSqr(this) > 64.0) {
                this.setCustomer(null);
            }
        }
        // weit vom Stand fort (geschoben, gestoßen, verirrt): zurück hinter die Theke
        if (this.home != null && this.tickCount % 40 == 0 && this.distanceToSqr(Vec3.atBottomCenterOf(this.home)) > STRAY * STRAY) {
            this.getNavigation().stop();
            this.teleportTo(this.home.getX() + 0.5, this.home.getY(), this.home.getZ() + 0.5);
        }
    }

    // =====================================================================================
    // Unverwundbar, bleibt
    // =====================================================================================

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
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

    /** Seit 4.0.4 eine eigene, etwas rauere Menschenstimme. */
    @Override
    public float getVoicePitch() {
        return 0.9f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.1f;
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.putString("PersonName", this.personName);
        output.putInt("TradesUsed", this.tradesUsed);
        output.putLong("ClosedUntil", this.closedUntil);
        if (this.home != null) {
            output.store("Home", BlockPos.CODEC, this.home);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(input.getIntOr("Variant", 0), 0, VARIANTS - 1));
        this.personName = input.getStringOr("PersonName", "");
        this.tradesUsed = input.getIntOr("TradesUsed", 0);
        this.closedUntil = input.getLongOr("ClosedUntil", 0L);
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
        if (this.home != null) {
            this.setHomeTo(this.home, HOME_RADIUS);
        }
        if (!this.personName.isEmpty()) {
            this.updateName();
        }
    }
}
