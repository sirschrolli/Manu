package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.economy.citizen.CoinTrader;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.fortune.Teller;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;

/**
 * Wer auf dem Jahrmarkt hinter der Theke steht (seit 2.0): Er handelt wie jeder andere Händler ({@link Trading}), nur mit Waren, die es so nur heute gibt ({@link Stalls}). Die Wahrsagerin
 * handelt nicht, sie schaut in ihre Kugel ({@link Oracle}) oder legt die Karten.
 */
public class KeeperEntity extends RevellerEntity implements CoinTrader, Teller, TalkPayload.Partner {
    private static final EntityDataAccessor<Byte> DATA_STALL = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.BYTE);

    private List<Trading.Offer> goods = List.of();
    private int tradesUsed;
    private long closedUntil;
    private @Nullable Player customer;
    /** Wen er schon angerufen hat (und wann zuletzt). */
    private final Map<UUID, Long> greeted = new HashMap<>();

    public KeeperEntity(EntityType<? extends KeeperEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STALL, (byte) 0);
    }

    void keeps(FairProp stall, List<Trading.Offer> goods) {
        this.entityData.set(DATA_STALL, (byte) stall.ordinal());
        this.goods = goods;
    }

    public FairProp stall() {
        return FairProp.of(this.entityData.get(DATA_STALL));
    }

    /** Ruft er diesem Spieler jetzt etwas zu? Jedem nur alle zwei Minuten, sonst wird es lästig. */
    boolean calls(UUID player, long now) {
        Long last = this.greeted.get(player);
        if (last != null && now - last < 2400L) {
            return false;
        }
        this.greeted.put(player, now);
        return true;
    }

    // =====================================================================================
    // Handel
    // =====================================================================================

    @Override
    public boolean canTrade() {
        return !this.goods.isEmpty() && this.isAlive();
    }

    @Override
    public List<Trading.Offer> baseOffers() {
        return this.goods;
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
    }

    @Override
    public String skinTexture() {
        return "";
    }

    @Override
    public boolean feminineVoice() {
        return this.isFeminine();
    }

    @Override
    public String professionKey() {
        return "court.kingdomsatwar.trade." + this.trade() + (this.isFeminine() ? ".female" : "");
    }

    @Override
    public Component traderName() {
        return Component.literal(this.personName());
    }

    // =====================================================================================
    // Karten und Kugel
    // =====================================================================================

    @Override
    public MutableComponent title() {
        return Component.literal(this.personName());
    }

    @Override
    public void refuse(Player player) {
        this.playSound(ModSounds.humanNo(true), 0.7f, this.getVoicePitch());
    }

    @Override
    public void greet(Player player) {
        this.playSound(ModSounds.humanYes(true), 0.7f, this.getVoicePitch());
    }

    @Override
    public void reading(Player player, TarotCard card) {
        this.act("redet_c");
    }

    @Override
    public void answered(ServerPlayer player, int option) {
        if (this.stall() == FairProp.FORTUNE) {
            Oracle.ask(player, this, option);
        }
    }

    /** Um die Wahrsagerin schweben Zeichen. */
    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.stall() == FairProp.FORTUNE && this.random.nextInt(7) == 0) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = 0.5 + this.random.nextDouble() * 0.4;
            this.level().addParticle(ParticleTypes.ENCHANT, this.getX() + Math.cos(a) * r, this.getY() + 1.6 + this.random.nextDouble() * 0.5, this.getZ() + Math.sin(a) * r, -Math.cos(a) * r, -0.5,
                    -Math.sin(a) * r);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server && hand == InteractionHand.MAIN_HAND && this.level() instanceof ServerLevel && this.isAlive()) {
            Fairs.talk(server, this);                                                          // (die Begrüßung spielt das Handelsfenster)
        }
        return InteractionResult.SUCCESS;
    }
}
