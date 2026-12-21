package io.github.sirschrolli.kingdomsatwar.entity.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CoinTrader;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.TradeFace;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Goblin-Händler (seit 3.3.2): Unten am Fuß der Wendeltreppe hat auf der zweiten (und der vierten) Ebene eines Dungeons ein Goblin
 * seinen Stand – hinter einem Tresen aus Fässern, die Kiepe voller Waren auf dem Rücken, eine Laterne an der Hüfte. Er verkauft, was man
 * da unten braucht: Heiltränke, Regeneration, Nachtsicht (für die Dunkelkammer), Pfeile, Proviant, einen goldenen Apfel – teuer, aber er
 * ist eben der Einzige. Gehandelt wird gegen Münzen ({@link Trading}); er rührt sich nicht von der Stelle und lässt sich nicht verletzen.
 */
public class GoblinTrader extends AbstractVillager implements CoinTrader {
    private static final EntityDataAccessor<Boolean> DATA_TRADING = SynchedEntityData.defineId(GoblinTrader.class, EntityDataSerializers.BOOLEAN);
    /** Wo das Gesicht in seiner Haut liegt (256 × 128: der Kopf vorn). */
    private static final TradeFace FACE = new TradeFace(67, 12, 12, 256, 128, -1, -1, 16);
    /** Goblin-Namen. */
    private static final String[] NAMES = {"Grimsnik", "Kratzfuß", "Nubbel", "Ratzgold", "Schnorr", "Wizzlok", "Gnarf", "Pfennigbiss",
            "Zackel", "Mumpitz"};

    private long tradeSeed;
    private int stock;
    private int tradesUsed;
    private long closedUntil;
    private int floor;
    private @Nullable Player customer;
    private int customerTicks;

    public GoblinTrader(EntityType<? extends GoblinTrader> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.0).add(Attributes.FOLLOW_RANGE, 12.0);
    }

    /** Richtet ihn ein: auf welcher Ebene er steht (tiefer: bessere Waren), sein Name, der Zufall für die Waren. */
    public void setup(int floor, long seed) {
        this.floor = floor;
        this.tradeSeed = seed | 1L;
        this.setCustomName(Component.literal(NAMES[(int) Math.floorMod(seed >>> 3, (long) NAMES.length)]));
        this.setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRADING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        this.goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Handeln
    // =====================================================================================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.NAME_TAG) || stack.is(Items.LEAD) || stack.getItem() instanceof SpawnEggItem || !this.isAlive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (hand == InteractionHand.MAIN_HAND) {
                player.awardStat(Stats.TALKED_TO_VILLAGER);
            }
            Trading.open(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    /** Die Angebote laufen über {@link Trading} (Münzen); der Händlerbildschirm von Minecraft bleibt leer. */
    @Override
    protected void updateTrades(ServerLevel level) {
    }

    @Override
    public boolean canTrade() {
        return true;
    }

    @Override
    public List<Trading.Offer> baseOffers() {
        if (this.tradeSeed == 0L) {
            this.tradeSeed = this.random.nextLong() | 1L;
        }
        List<Trading.Offer> offers = offers(this.floor, this.tradeSeed * 31L + this.stock);
        // seit 1.0 Beta 11: Goblins haben aus den Tiefen je ein Rezept des Nethers und des Abgrunds dabei (teuer)
        if (this.level() instanceof net.minecraft.server.level.ServerLevel server) {
            offers = new java.util.ArrayList<>(offers);
            offers.addAll(Trading.recipeOffers(server.getServer(), null, List.of(io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.NETHER,
                    io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.ABYSS), 0, 90));
        }
        return offers;
    }

    /**
     * Was ein Goblin auf dieser Ebene verkauft: immer Heiltränke, dazu fünf aus Regeneration, Nachtsicht, Feuerschutz, Wurfheiltrank,
     * Pfeilen, Brot, gebratenem Fleisch und goldenen Karotten; ab der vierten Ebene auch ein goldener Apfel. Preise in Bronze (der
     * Goblin nimmt einen kräftigen Aufschlag).
     */
    public static List<Trading.Offer> offers(int floor, long seed) {
        RandomSource random = RandomSource.create(seed);
        List<Trading.Offer> list = new ArrayList<>();
        list.add(Trading.Offer.buy(PotionContents.createItemStack(Items.POTION, Potions.HEALING), 38 + random.nextInt(9)));
        List<Trading.Offer> pool = new ArrayList<>(List.of(
                Trading.Offer.buy(PotionContents.createItemStack(Items.POTION, Potions.REGENERATION), 55 + random.nextInt(11)),
                Trading.Offer.buy(PotionContents.createItemStack(Items.POTION, Potions.NIGHT_VISION), 30 + random.nextInt(9)),
                Trading.Offer.buy(PotionContents.createItemStack(Items.POTION, Potions.FIRE_RESISTANCE), 40 + random.nextInt(9)),
                Trading.Offer.buy(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING), 52 + random.nextInt(9)),
                Trading.Offer.buy(Items.ARROW, 16, 14 + random.nextInt(5)),
                Trading.Offer.buy(Items.BREAD, 6, 9 + random.nextInt(4)),
                Trading.Offer.buy(Items.COOKED_BEEF, 4, 12 + random.nextInt(5)),
                Trading.Offer.buy(Items.GOLDEN_CARROT, 3, 18 + random.nextInt(7))));
        for (int k = 0; k < 5 && !pool.isEmpty(); k++) {
            list.add(pool.remove(random.nextInt(pool.size())));
        }
        if (floor >= 3) {
            list.add(Trading.Offer.buy(Items.GOLDEN_APPLE, 1, 95 + random.nextInt(21)));
        }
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

    /** Nach der Pause hat er neue Waren aus der Kiepe gekramt. */
    @Override
    public boolean isClosed() {
        if (this.closedUntil > 0 && System.currentTimeMillis() >= this.closedUntil) {
            this.closedUntil = 0;
            this.tradesUsed = 0;
            this.stock++;
            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY(1.0), this.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
            }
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
        this.setTradingPlayer(customer);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        super.setTradingPlayer(player);
        if (!this.level().isClientSide()) {
            this.entityData.set(DATA_TRADING, player != null);
        }
    }

    /** Handelt gerade (auch auf dem Client – dann reibt er sich die Hände). */
    public boolean isShowingTrade() {
        return this.entityData.get(DATA_TRADING);
    }

    @Override
    public String skinTexture() {
        return KingdomsAtWar.id("textures/entity/goblin_trader/goblin_trader.png").toString();
    }

    @Override
    public TradeFace face() {
        return FACE;
    }

    @Override
    public SoundEvent openSound() {
        return ModSounds.GOBLIN.ambient().get();
    }

    @Override
    public SoundEvent agreeSound() {
        return ModSounds.GOBLIN_YES.get();
    }

    @Override
    public SoundEvent refuseSound() {
        return ModSounds.GOBLIN_NO.get();
    }

    @Override
    public String professionKey() {
        return "entity.kingdomsatwar.goblin_trader.profession";
    }

    @Override
    public Component traderName() {
        Component custom = this.getCustomName();
        return custom != null ? custom : Component.translatable(this.getType().getDescriptionId());
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            return;
        }
        if (this.customer != null && (--this.customerTicks <= 0 || !this.customer.isAlive() || this.customer.distanceToSqr(this) > 64.0)) {
            this.setCustomer(null);
        }
    }

    // =====================================================================================
    // Sonstiges
    // =====================================================================================

    /** Er lässt sich nicht verletzen (nur im Kreativmodus und durch die Leere). */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.isCreativePlayer() || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putLong("TradeSeed", this.tradeSeed);
        output.putInt("Stock", this.stock);
        output.putInt("TradesUsed", this.tradesUsed);
        output.putLong("ClosedUntil", this.closedUntil);
        output.putInt("Floor", this.floor);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.tradeSeed = input.getLongOr("TradeSeed", 0L);
        this.stock = input.getIntOr("Stock", 0);
        this.tradesUsed = input.getIntOr("TradesUsed", 0);
        this.closedUntil = input.getLongOr("ClosedUntil", 0L);
        this.floor = input.getIntOr("Floor", 1);
    }

    /** Seit 4.0.4 eine eigene Koboldstimme (Kichern, Murmeln, „hehe“) statt der des fahrenden Händlers. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.GOBLIN.ambient().get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GOBLIN.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GOBLIN.death().get();
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean validTrade) {
        return validTrade ? ModSounds.GOBLIN_YES.get() : ModSounds.GOBLIN_NO.get();
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return ModSounds.GOBLIN_YES.get();
    }

    /** Die Koboldstimme ist schon hoch und krächzend; nur ein wenig Schwankung. */
    @Override
    public float getVoicePitch() {
        return 0.96f + this.random.nextFloat() * 0.1f;
    }
}
