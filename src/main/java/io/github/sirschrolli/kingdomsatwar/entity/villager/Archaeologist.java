package io.github.sirschrolli.kingdomsatwar.entity.villager;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CoinTrader;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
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
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Archäologe (seit 3.3.9): ein Gelehrter, der an seiner Ausgrabung in den Resten der alten Königreiche gräbt – Tropenhelm, Hemd
 * mit hochgekrempelten Ärmeln, Weste voller Taschen, eine Umhängetasche, in der Hand ein Pinsel. Er bleibt bei seinem Feldtisch, geht
 * ein paar Schritte auf und ab und handelt gegen Münzen ({@link Trading}): Er kauft alte Münzen, Tontafeln und Statuetten an und
 * verkauft Pinsel und Karten zu einer anderen Grabung (ein rotes X). Unverwundbar wie der Dungeonhändler.
 *
 * <p>Drei Gesichter: ein Gelehrter mit grauem Schnurrbart und Brille, ein junger Grabungshelfer und eine Archäologin.
 */
public class Archaeologist extends PathfinderMob implements CoinTrader, Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(Archaeologist.class, EntityDataSerializers.BYTE);

    /** Anzahl der Gesichter (das letzte ist eine Frau). */
    public static final int VARIANTS = 3;
    /** Wie weit er sich von seinem Feldtisch entfernt. */
    public static final int HOME_RADIUS = 4;
    /** Von hier wird er zurückgeholt (geschoben, gestoßen, in die Grube gefallen). */
    private static final double STRAY = 10.0;

    /** Das besondere Angebot: eine Karte zu einer anderen Grabung (sie entsteht erst beim Handel). */
    public static final String MAP_OFFER = "dig_map";
    // ---- die Preise (in Bronze; ein Silber sind 9, ein Gold 81)
    /** Eine Karte zu einer anderen Grabung: 1 Gold. */
    public static final int MAP_PRICE = 81;
    /** Ein Pinsel: 2 Silber. */
    public static final int BRUSH_PRICE = 18;
    /** Was er für eine alte Münze zahlt: 6 Bronze. */
    public static final int COIN_PRICE = 6;
    /** Für eine Tontafel: 2 Silber. */
    public static final int TABLET_PRICE = 18;
    /** Für eine Statuette: 1 Gold. */
    public static final int STATUETTE_PRICE = 81;

    private String personName = "";
    private @Nullable BlockPos home;
    private int tradesUsed;
    private long closedUntil;
    private @Nullable Player customer;
    private int customerTicks;

    public Archaeologist(EntityType<? extends Archaeologist> type, Level level) {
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
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.6f));
        this.goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 0.5));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.4, 0.02f));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Aussehen und Name
    // =====================================================================================

    public int getVariant() {
        return Mth.clamp(this.entityData.get(DATA_VARIANT), 0, VARIANTS - 1);
    }

    @Override
    public String trade() {
        return "scholar";
    }

    @Override
    public boolean isFeminine() {
        return this.getVariant() == VARIANTS - 1;
    }

    public static Identifier texture(int variant) {
        return KingdomsAtWar.id("textures/entity/villager/archaeologist_" + (Mth.clamp(variant, 0, VARIANTS - 1) + 1) + ".png");
    }

    public Identifier texture() {
        return texture(this.getVariant());
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    /** Sein Name mit Titel („Archäologe Konrad“). */
    public Component title() {
        return Component.translatable(this.isFeminine() ? "entity.kingdomsatwar.archaeologist.titled_female" : "entity.kingdomsatwar.archaeologist.titled",
                this.personName.isEmpty() ? "?" : this.personName);
    }

    /** Stellt ihn auf (Gesicht, Name, Platz am Feldtisch) – an seiner Grabung oder aus dem Spawn-Ei. */
    public void setup(int variant, String name, BlockPos home) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, VARIANTS - 1));
        this.personName = name;
        this.home = home.immutable();
        this.setHomeTo(this.home, HOME_RADIUS);
        this.updateName();
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BRUSH));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    private void updateName() {
        this.setCustomName(this.title().copy().withStyle(ChatFormatting.GOLD));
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
            this.getNavigation().stop();
            this.getLookControl().setLookAt(player, 30.0f, 30.0f);
            Trading.open(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canTrade() {
        return true;
    }

    /** Was er kauft und verkauft (die Karte entsteht erst beim Handel). */
    @Override
    public List<Trading.Offer> baseOffers() {
        return offers();
    }

    public static List<Trading.Offer> offers() {
        List<Trading.Offer> list = new ArrayList<>();
        list.add(Trading.Offer.special(MAP_OFFER, mapIcon(), MAP_PRICE));
        list.add(Trading.Offer.buy(Items.BRUSH, 1, BRUSH_PRICE));
        list.add(Trading.Offer.sell(Archaeology.ANCIENT_COIN.get(), 1, COIN_PRICE));
        list.add(Trading.Offer.sell(Archaeology.CLAY_TABLET.get(), 1, TABLET_PRICE));
        list.add(Trading.Offer.sell(Archaeology.STATUETTE.get(), 1, STATUETTE_PRICE));
        return list;
    }

    /** Das Bild der Karte im Handelsfenster. */
    public static ItemStack mapIcon() {
        ItemStack shown = Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.dig_site");
        shown.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("lore.kingdomsatwar.map.dig_site")
                .withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)))));
        return shown;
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
        return "villager.kingdomsatwar.profession.archaeologist" + (this.isFeminine() ? ".female" : "");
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
            this.getNavigation().stop();
            this.getLookControl().setLookAt(this.customer, 30.0f, 30.0f);
            if (--this.customerTicks <= 0 || !this.customer.isAlive() || this.customer.distanceToSqr(this) > 64.0) {
                this.setCustomer(null);
            }
        }
        // weit fort (geschoben, gestoßen, in die Grube gefallen): zurück an den Feldtisch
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

    /** Seit 4.0.4 eine eigene Menschenstimme. */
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
