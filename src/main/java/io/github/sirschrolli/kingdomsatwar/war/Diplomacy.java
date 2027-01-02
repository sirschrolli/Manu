package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.item.ParoleItem;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.CastlePlan;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Verhandeln mit den Reichen (seit 3.0.2). An jedem Hof steht ein Gesandter ({@link RealmEnvoyEntity}); bei ihm schließt man
 * Frieden (gegen Sühnegeld – je mehr Krieger das Reich verloren hat, desto weniger), nimmt die Unterwerfung eines geschlagenen Reichs
 * an (es zahlt dann Tribut), schließt einen Handelsvertrag und später ein Bündnis (mit Waffenhilfe), tauscht Gefangene aus oder fordert
 * Lösegeld. Wer mit einer weißen Fahne kommt, den greifen die Krieger nicht an. Was mit wem abgemacht ist, steht in
 * {@link RealmState.Pact}.
 *
 * <p>Krieg bricht alle Abmachungen; wer die Waffenruhe nach einem Frieden bricht oder unter der weißen Fahne angreift, mit dem
 * verhandelt das Reich drei Tage lang nicht.
 */
public final class Diplomacy {
    public static final long DAY = 24000L;
    /** So viel Wohlwollen kostet es, einem Reich den Krieg zu erklären, und so viel bringen Frieden, ein Handelsvertrag und ein Bündnis. */
    private static final int WAR_ANGER = -35;
    private static final int PEACE_JOY = 10;
    private static final int TRADE_JOY = 6;
    private static final int ALLIANCE_JOY = 12;
    /** So lange nach einem Frieden gilt die Waffenruhe: Wer sie bricht, ist wortbrüchig. */
    public static final long TRUCE = 3 * DAY;
    /** So lange verhandelt ein Reich nicht mit dem, der es betrogen hat. */
    public static final long REFUSE = 3 * DAY;
    /** So lange gilt die weiße Fahne eines Verräters nichts. */
    public static final long FAITHLESS = DAY;
    /** So lange muss ein Handelsvertrag bestehen, ehe das Reich ein Bündnis schließt. */
    public static final long ALLIANCE_AFTER = 3 * DAY;
    /** Waffenhilfe gibt es höchstens alle drei Tage … */
    public static final long AID_EVERY = 3 * DAY;
    /** … und sie bleibt einen Tag. */
    public static final long AID_TIME = DAY;
    /** Höchstens so viele eigene Soldaten hält ein Reich gefangen (der älteste geht verloren). */
    public static final int MAX_PRISONERS = 6;
    /** Höchstens so viele Tage Tribut sammeln sich an. */
    public static final int MAX_TRIBUTE_DAYS = 7;
    /** Rabatt in den Dörfern eines Reichs mit Handelsvertrag … */
    public static final int TRADE_DISCOUNT = 10;
    /** … und im Bündnis. */
    public static final int ALLIANCE_DISCOUNT = 15;
    /** Wie oft ein eigener Soldat, der gegen Krieger eines Reichs fällt, in Gefangenschaft gerät. */
    public static final float CAPTURE_CHANCE = 0.4f;
    /** Wie oft sich ein Ritter oder Hauptmann ergibt, statt zu fallen. */
    public static final float KNIGHT_YIELDS = 0.3f;
    public static final float CAPTAIN_YIELDS = 0.2f;

    /** Was der Gesandte anbietet. */
    public enum Offer {
        PEACE, SUBMIT, PLEDGE, TRIBUTE, TRADE, ALLIANCE, AID, EXCHANGE, RANSOM, BUYBACK, GIFT_PURSE, GIFT_WISH, GIFT_CHEST, WARD, EMBARGO, EMBARGO_LIFT, EMBARGO_JOIN;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Offer byId(String id) {
            for (Offer offer : values()) {
                if (offer.id().equals(id)) {
                    return offer;
                }
            }
            return null;
        }
    }

    /** Wie man zu einem Reich steht. */
    public enum Standing {
        WAR, PEACE, TRADE, ALLIANCE, CONQUERED;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /** Ein Angebot im Fenster: Preis in Bronze (negativ: das Reich zahlt), ob es geht, und sonst warum nicht. */
    public record Option(Offer offer, int price, boolean enabled, Component note) {}

    private Diplomacy() {}

    // =====================================================================================
    // Preise
    // =====================================================================================

    /** Wie groß das Reich zählt: Bergfried 1, Burg 2, Festung 3, Stammburg 4. */
    public static int size(Realm realm) {
        return switch (realm.seat()) {
            case KEEP -> 1;
            case CASTLE -> 2;
            case FORTRESS -> 3;
            case STRONGHOLD -> 4;
        };
    }

    /** Wie viel das Reich von seiner Besatzung verloren hat (0 bis 1; ersetzte Krieger zählen nicht mehr). */
    public static double losses(ServerLevel level, Realm realm) {
        int garrison = CastlePlan.of(realm).garrison(realm).size();
        return garrison <= 0 ? 0.0 : Math.min(1.0, RealmState.of(level).fallen(realm) / (double) garrison);
    }

    /** Sühnegeld für den Frieden: 4 Silber je Größe, weniger, je mehr Krieger das Reich verloren hat (bei der Hälfte nichts). */
    public static int peacePrice(ServerLevel level, Realm realm) {
        return (int) Math.round(36 * size(realm) * Math.max(0.0, 1.0 - 2.0 * losses(level, realm)));
    }

    /** Hat das Reich die Hälfte seiner Besatzung verloren? Dann unterwirft es sich (und zahlt Tribut). */
    public static boolean beaten(ServerLevel level, Realm realm) {
        return losses(level, realm) >= 0.5;
    }

    /** Ein Handelsvertrag: 3 Silber je Größe. */
    public static int tradePrice(Realm realm) {
        return 27 * size(realm);
    }

    /** Ein Bündnis: 1 Gold je Größe. */
    public static int alliancePrice(Realm realm) {
        return 81 * size(realm);
    }

    /** Tribut eines unterworfenen Reichs je Tag (halb so viel wie ein erobertes, in Bronze). */
    public static int tributePerDay(Realm realm) {
        return Math.max(1, (int) Math.round(6 * realm.tributeScale()));
    }

    /** Lösegeld für einen gefangenen Ritter (2 Silber) oder Hauptmann (3 Silber), nach dem Reichtum des Reichs. */
    public static int ransom(Realm realm, WarriorRole role) {
        int base = role == WarriorRole.CAPTAIN ? 27 : 18;
        double wealth = realm.has(Realm.Trait.RICH) ? 1.5 : realm.has(Realm.Trait.POOR) ? 0.5 : 1.0;
        return Math.max(1, (int) Math.round(base * wealth));
    }

    /** Was es kostet, einen eigenen Soldaten freizukaufen: 3 Silber je Rang (der Grundrang zählt mit). */
    public static int buyBack(CompoundTag soldier) {
        return 27 * (1 + soldier.getIntOr("Rank", 0));
    }

    // =====================================================================================
    // Wie man zueinander steht
    // =====================================================================================

    public static Standing standing(ServerLevel level, Realm realm, UUID player) {
        RealmState state = RealmState.of(level);
        if (state.isConquered(realm)) {
            return Standing.CONQUERED;
        }
        if (state.atWar(realm, player)) {
            return Standing.WAR;
        }
        RealmState.Pact pact = state.pactIfPresent(realm, player);
        if (pact == null) {
            return Standing.PEACE;
        }
        return switch (pact.treaty()) {
            case TRADE -> Standing.TRADE;
            case ALLIANCE -> Standing.ALLIANCE;
            case NONE -> Standing.PEACE;
        };
    }

    /** Ist der Spieler mit dem Reich verbündet? */
    public static boolean allied(ServerLevel level, Realm realm, UUID player) {
        RealmState state = RealmState.of(level);
        RealmState.Pact pact = state.pactIfPresent(realm, player);
        return pact != null && pact.treaty() == RealmState.Treaty.ALLIANCE && !state.atWar(realm, player) && !state.isConquered(realm);
    }

    /** Rabatt in den Dörfern des Reichs durch Verträge (in Prozent). */
    public static int discount(ServerLevel level, Realm realm, UUID player) {
        RealmState state = RealmState.of(level);
        RealmState.Pact pact = state.pactIfPresent(realm, player);
        if (pact == null || state.atWar(realm, player)) {
            return 0;
        }
        return switch (pact.treaty()) {
            case TRADE -> TRADE_DISCOUNT;
            case ALLIANCE -> ALLIANCE_DISCOUNT;
            case NONE -> 0;
        };
    }

    /** Wie viele Tage Tribut beim Gesandten liegen (höchstens sieben). */
    public static int tributeDays(ServerLevel level, Realm realm, UUID player) {
        RealmState.Pact pact = RealmState.of(level).pactIfPresent(realm, player);
        if (pact == null || !pact.tributary()) {
            return 0;
        }
        return (int) Math.min(MAX_TRIBUTE_DAYS, Math.max(0L, (level.getGameTime() - pact.tributeFrom()) / DAY));
    }

    /** Bis wann das Reich nicht verhandelt (Spielzeit; vorbei, wenn nicht mehr in der Zukunft). */
    public static long refusesUntil(ServerLevel level, Realm realm, UUID player) {
        RealmState.Pact pact = RealmState.of(level).pactIfPresent(realm, player);
        return pact == null ? 0L : pact.refuseUntil();
    }

    // =====================================================================================
    // Krieg, Wortbruch, weiße Fahne
    // =====================================================================================

    /**
     * Der Spieler liegt nun mit dem Reich im Krieg (statt {@link RealmState#declareWar} überall, wo das Spiel Krieg erklärt): Verträge,
     * Bündnis und Tribut sind nichtig; wer so kurz nach einem Frieden wieder Krieg führt, ist wortbrüchig.
     */
    public static void war(ServerLevel level, Realm realm, UUID player) {
        war(level, realm, player, false);
    }

    /** {@code theirs}: Das Reich greift an (sonst war es der Spieler). */
    public static void war(ServerLevel level, Realm realm, UUID player, boolean theirs) {
        RealmState state = RealmState.of(level);
        boolean before = state.atWar(realm, player);
        state.declareWar(realm, player);
        if (before || !state.atWar(realm, player)) {
            state.save(level);
            return;
        }
        // (seit 2.0: Wer ein Mündel dieses Reichs bei sich hat oder ihm einen der Seinen als Pfand gab, bricht damit sein Wort)
        if (theirs) {
            io.github.sirschrolli.kingdomsatwar.embassy.Wards.recalled(level, realm, player);
        } else {
            Goodwill.add(level, realm, player, WAR_ANGER);
            io.github.sirschrolli.kingdomsatwar.embassy.Wards.betrayed(level, realm, player);
        }
        // seit Teil 10: Ein Vasall und sein Herr stehen füreinander ein
        for (Realm other : io.github.sirschrolli.kingdomsatwar.war.feud.Vassals.dragged(level, realm, player)) {
            ServerPlayer told = level.getServer().getPlayerList().getPlayer(player);
            if (told != null) {
                told.sendSystemMessage(Component.translatable("feud.kingdomsatwar.dragged", other.displayName(), realm.shortName()).withStyle(ChatFormatting.RED));
            }
            war(level, other, player, theirs);
        }
        RealmState.Pact pact = state.pactIfPresent(realm, player);
        if (pact != null) {
            long now = level.getGameTime();
            ServerPlayer online = level.getServer().getPlayerList().getPlayer(player);
            boolean bound = pact.treaty() != RealmState.Treaty.NONE || pact.tributary();
            if (pact.peaceAt() >= 0L && now - pact.peaceAt() < TRUCE) {
                pact.setRefuseUntil(Math.max(pact.refuseUntil(), now + REFUSE));
                if (online != null) {
                    online.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.oathbreaker", realm.displayName())
                            .withStyle(ChatFormatting.RED));
                }
            } else if (bound && online != null) {
                online.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.void", realm.displayName())
                        .withStyle(ChatFormatting.RED));
            }
            pact.setTreaty(RealmState.Treaty.NONE);
            pact.setTributary(false);
        }
        state.save(level);
    }

    /**
     * Wen die Krieger des Reichs ziehen lassen: wer unter der weißen Fahne kommt, und – solange kein Krieg ist – wer einen Vertrag mit
     * dem Reich hat oder dem es Tribut zahlt.
     */
    public static boolean welcome(ServerLevel level, Realm realm, Player player) {
        if (underWhiteFlag(level, player, realm) || io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.parleys(level, realm, player)) {
            return true;                                                                     // (Teil 10: Über einer ausgehungerten Burg weht die weiße Fahne)
        }
        RealmState state = RealmState.of(level);
        if (state.atWar(realm, player.getUUID())) {
            return false;
        }
        RealmState.Pact pact = state.pactIfPresent(realm, player.getUUID());
        return pact != null && (pact.treaty() != RealmState.Treaty.NONE || pact.tributary());
    }

    /** Hält der Spieler eine weiße Fahne (ein weißes Banner ohne Muster) in einer Hand? */
    public static boolean whiteFlag(Player player) {
        return flag(player.getMainHandItem()) || flag(player.getOffhandItem());
    }

    private static boolean flag(ItemStack stack) {
        return stack.is(Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE))
                && stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty();
    }

    /** Achtet das Reich die weiße Fahne dieses Spielers (er hält eine, und er hat sie nicht verraten)? */
    public static boolean underWhiteFlag(ServerLevel level, Player player, Realm realm) {
        if (!whiteFlag(player)) {
            return false;
        }
        RealmState.Pact pact = RealmState.of(level).pactIfPresent(realm, player.getUUID());
        return pact == null || level.getGameTime() >= pact.faithlessUntil();
    }

    /**
     * Verrat: Der Spieler hat unter der weißen Fahne einen Krieger oder den Gesandten des Reichs angegriffen. Einen Tag lang gilt seine
     * Fahne nichts, drei Tage verhandelt das Reich nicht mit ihm, und er liegt mit ihm im Krieg.
     */
    public static void treachery(ServerLevel level, ServerPlayer player, Realm realm) {
        RealmState state = RealmState.of(level);
        RealmState.Pact pact = state.pact(realm, player.getUUID());
        long now = level.getGameTime();
        if (now < pact.faithlessUntil()) {
            return;
        }
        pact.setFaithlessUntil(now + FAITHLESS);
        pact.setRefuseUntil(Math.max(pact.refuseUntil(), now + REFUSE));
        state.save(level);
        war(level, realm, player.getUUID());
        player.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.treachery", realm.displayName()).withStyle(ChatFormatting.RED));
        level.playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1.0f, 0.8f);
    }

    /** Wer den Gesandten angreift, liegt mit dem Reich im Krieg und kann drei Tage nicht verhandeln. */
    public static void envoyAttacked(ServerLevel level, ServerPlayer player, Realm realm) {
        RealmState state = RealmState.of(level);
        RealmState.Pact pact = state.pact(realm, player.getUUID());
        long now = level.getGameTime();
        boolean news = pact.refuseUntil() <= now;
        pact.setRefuseUntil(Math.max(pact.refuseUntil(), now + REFUSE));
        state.save(level);
        war(level, realm, player.getUUID());
        if (news) {
            player.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.envoy_attacked", realm.displayName())
                    .withStyle(ChatFormatting.RED));
        }
    }

    // =====================================================================================
    // Was der Gesandte anbietet
    // =====================================================================================

    /** Die Angebote für diesen Spieler (nur die, die gerade passen; was noch nicht geht, mit dem Grund). */
    public static List<Option> options(ServerLevel level, ServerPlayer player, Realm realm) {
        RealmState state = RealmState.of(level);
        UUID id = player.getUUID();
        long now = level.getGameTime();
        List<Option> out = new ArrayList<>();
        if (state.isConquered(realm) || state.isLordFallen(realm)) {
            return out;
        }
        RealmState.Pact pact = state.pactIfPresent(realm, id);
        long refuse = pact == null ? 0L : pact.refuseUntil();
        Component refusal = refuse > now ? Component.translatable("diplomacy.kingdomsatwar.note.refuses", days(refuse - now)) : null;
        Standing standing = standing(level, realm, id);
        if (standing == Standing.WAR) {
            if (beaten(level, realm)) {
                out.add(gate(Offer.SUBMIT, 0, refusal, Component.translatable("diplomacy.kingdomsatwar.note.submit", Coins.format(tributePerDay(realm)))));
            }
            int price = Goodwill.price(level, realm, id, Reign.peacePrice(level, realm, id));
            out.add(gate(Offer.PEACE, price, refusal != null ? refusal : afford(player, price), null));
            // (seit 2.0: Frieden ohne Sühnegeld, wenn einer der Seinen als Pfand mit an ihren Hof geht)
            var hostage = io.github.sirschrolli.kingdomsatwar.embassy.Pledges.candidate(player.level(), player);
            out.add(gate(Offer.PLEDGE, 0, refusal != null ? refusal : hostage == null ? Component.translatable("pledge.kingdomsatwar.none") : null,
                    hostage == null ? null : Component.translatable("pledge.kingdomsatwar.note", hostage.getDisplayName(), io.github.sirschrolli.kingdomsatwar.embassy.Pledges.DAYS)));
        } else {
            if (pact != null && pact.tributary()) {
                int days = tributeDays(level, realm, id);
                out.add(gate(Offer.TRIBUTE, -days * tributePerDay(realm), days <= 0
                        ? Component.translatable("diplomacy.kingdomsatwar.note.tribute_wait", hours(DAY - (now - pact.tributeFrom()) % DAY)) : null,
                        null));
            }
            // (seit 2.0: Mit wem man gerade keinen Handel treibt, mit dem schließt man keinen Vertrag)
            Component sealed = io.github.sirschrolli.kingdomsatwar.embassy.Embargoes.pressure(level.getServer(), id, realm) < 0 ? null : Component.translatable("embargo.kingdomsatwar.sealed");
            if (standing == Standing.PEACE) {
                int price = Goodwill.price(level, realm, id, tradePrice(realm));
                out.add(gate(Offer.TRADE, price, refusal != null ? refusal : sealed != null ? sealed : afford(player, price), null));
            }
            if (standing == Standing.PEACE || standing == Standing.TRADE) {
                int price = Goodwill.price(level, realm, id, alliancePrice(realm));
                // (seit dem Hofball: Wer einem herzlich zugetan ist, braucht weder Handel noch Bedenkzeit)
                Component wait = Goodwill.warm(level, realm, id) ? null : standing == Standing.PEACE ? Component.translatable("diplomacy.kingdomsatwar.note.trade_first")
                        : now - pact.since() < ALLIANCE_AFTER
                        ? Component.translatable("diplomacy.kingdomsatwar.note.alliance_wait", days(ALLIANCE_AFTER - (now - pact.since()))) : null;
                out.add(gate(Offer.ALLIANCE, price, refusal != null ? refusal : sealed != null ? sealed : wait != null ? wait : afford(player, price), null));
            }
            boolean owed = io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.favour(level, realm, id, false);
            if (standing == Standing.ALLIANCE || owed) {
                // (seit Teil 10: Wer dem Reich zum Sieg verhalf, dem schickt es auch ohne Bündnis und ohne Wartezeit Leute)
                long since = owed || pact == null || pact.aidAt() < 0L ? Long.MAX_VALUE : now - pact.aidAt();
                out.add(gate(Offer.AID, 0, refusal != null ? refusal : since < AID_EVERY
                        ? Component.translatable("diplomacy.kingdomsatwar.note.aid_wait", days(AID_EVERY - since)) : null,
                        Component.translatable("diplomacy.kingdomsatwar.note.aid", aidSize(level, realm, id))));
            }
        }
        if (standing != Standing.WAR) {
            // (seit 2.0: Geschenke, und ein Mündel als Pfand für den Frieden)
            io.github.sirschrolli.kingdomsatwar.embassy.Gifts.offers(level, player, realm, out);
            out.add(gate(Offer.WARD, 0, refusal != null ? refusal : io.github.sirschrolli.kingdomsatwar.embassy.Wards.why(level, player, realm),
                    Component.translatable("ward.kingdomsatwar.note", io.github.sirschrolli.kingdomsatwar.embassy.Wards.DAYS)));
            io.github.sirschrolli.kingdomsatwar.embassy.Embargoes.offers(level, player, realm, out);
        }
        // Gefangene: wer Ehrenworte des Reichs hat oder Leute in seiner Haft
        int paroles = paroles(player, realm).size();
        List<CompoundTag> captives = state.prisoners(realm, id);
        if (paroles > 0 && !captives.isEmpty()) {
            out.add(gate(Offer.EXCHANGE, 0, refusal, Component.translatable("diplomacy.kingdomsatwar.note.exchange", Math.min(paroles,
                    captives.size()))));
        }
        if (paroles > 0) {
            out.add(gate(Offer.RANSOM, -ransomFor(player, realm), refusal, Component.translatable("diplomacy.kingdomsatwar.note.ransom", paroles)));
        }
        if (!captives.isEmpty()) {
            int price = buyBack(captives.getFirst());
            out.add(gate(Offer.BUYBACK, price, refusal != null ? refusal : afford(player, price),
                    Component.translatable("diplomacy.kingdomsatwar.note.buyback", captives.size(), captiveName(captives.getFirst()))));
        }
        return out;
    }

    private static Option gate(Offer offer, int price, @Nullable Component blocked, @Nullable Component info) {
        return new Option(offer, price, blocked == null, blocked != null ? blocked : info != null ? info : Component.empty());
    }

    private static @Nullable Component afford(Player player, int price) {
        return Coins.canAfford(player, price) ? null : Component.translatable("diplomacy.kingdomsatwar.note.poor", Coins.format(price));
    }

    private static Component days(long ticks) {
        long days = Math.max(1L, (ticks + DAY - 1) / DAY);
        return Component.translatable(days == 1 ? "diplomacy.kingdomsatwar.day" : "diplomacy.kingdomsatwar.days", days);
    }

    private static Component hours(long ticks) {
        long minutes = Math.max(1L, ticks / 1200L);
        return Component.translatable("diplomacy.kingdomsatwar.minutes", minutes);
    }

    /** Wie viele Krieger die Waffenhilfe schickt: Bergfried 2, Burg 3, sonst 4. */
    public static int aidSize(Realm realm) {
        return Math.min(4, 1 + size(realm));
    }

    /** Ein Freund schickt mehr. */
    static int aidSize(ServerLevel level, Realm realm, UUID player) {
        return aidSize(realm) + (Goodwill.warm(level, realm, player) ? Goodwill.MORE_AID : 0);
    }

    /** Mit wem er gerade verhandelt: dem Gesandten bei Hof oder (seit dem Hofball) einem Herrscher, der bei ihm zu Gast ist. */
    public interface Partner {
        Realm realm();

        net.minecraft.world.entity.Entity body();

        /** Man ist sich einig. */
        void bow();
    }

    // =====================================================================================
    // Handeln
    // =====================================================================================

    /** Der Spieler nimmt ein Angebot an. Gibt die Antwort des Gesandten zurück (und ob es geklappt hat). */
    public static Result act(ServerLevel level, ServerPlayer player, Partner envoy, Offer offer) {
        Realm realm = envoy.realm();
        Option option = null;
        for (Option o : options(level, player, realm)) {
            if (o.offer() == offer) {
                option = o;
            }
        }
        if (option == null || !option.enabled()) {
            return Result.fail(option != null ? option.note() : Component.translatable("diplomacy.kingdomsatwar.note.unavailable"));
        }
        RealmState state = RealmState.of(level);
        UUID id = player.getUUID();
        long now = level.getGameTime();
        switch (offer) {
            case GIFT_PURSE, GIFT_WISH, GIFT_CHEST -> {
                return io.github.sirschrolli.kingdomsatwar.embassy.Gifts.give(player.level(), player, envoy, option);
            }
            case EMBARGO, EMBARGO_LIFT, EMBARGO_JOIN -> {
                return io.github.sirschrolli.kingdomsatwar.embassy.Embargoes.act(player.level(), player, envoy, offer);
            }
            case WARD -> {
                String name = io.github.sirschrolli.kingdomsatwar.embassy.Wards.take(player.level(), id, realm);
                agreed(level, player, envoy);
                Achievements.grant(player, "kingdoms/ward");
                return Result.ok(Component.translatable("ward.kingdomsatwar.done", name, realm.shortName()));
            }
            case PLEDGE -> {
                var hostage = io.github.sirschrolli.kingdomsatwar.embassy.Pledges.candidate(player.level(), player);
                if (hostage == null) {
                    return Result.fail(Component.translatable("pledge.kingdomsatwar.none"));
                }
                state.makePeace(realm, id);
                state.pact(realm, id).setPeaceAt(now);
                state.save(level);
                Component name = io.github.sirschrolli.kingdomsatwar.embassy.Pledges.send(player.level(), player, hostage, realm);
                agreed(level, player, envoy);
                return Result.ok(Component.translatable("pledge.kingdomsatwar.done", name, realm.shortName()));
            }
            case PEACE, SUBMIT -> {
                if (offer == Offer.PEACE && !Coins.pay(player, option.price())) {
                    return Result.fail(Component.translatable("diplomacy.kingdomsatwar.note.poor", Coins.format(option.price())));
                }
                state.makePeace(realm, id);
                RealmState.Pact pact = state.pact(realm, id);
                pact.setPeaceAt(now);
                if (offer == Offer.SUBMIT) {
                    pact.setTributary(true);
                    pact.setTributeFrom(now);
                }
                state.save(level);
                agreed(level, player, envoy);
                if (offer == Offer.PEACE) {
                    Goodwill.add(level, realm, id, PEACE_JOY);
                }
                return Result.ok(Component.translatable(offer == Offer.SUBMIT ? "diplomacy.kingdomsatwar.done.submit" : "diplomacy.kingdomsatwar.done.peace",
                        realm.shortName()));
            }
            case TRIBUTE -> {
                RealmState.Pact pact = state.pact(realm, id);
                int days = tributeDays(level, realm, id);
                int amount = days * tributePerDay(realm);
                Coins.give(player, amount);
                long elapsed = now - pact.tributeFrom();
                pact.setTributeFrom(elapsed >= MAX_TRIBUTE_DAYS * DAY ? now : pact.tributeFrom() + days * DAY);
                state.save(level);
                return Result.ok(Component.translatable("diplomacy.kingdomsatwar.done.tribute", Coins.format(amount), days));
            }
            case TRADE, ALLIANCE -> {
                if (!Coins.pay(player, option.price())) {
                    return Result.fail(Component.translatable("diplomacy.kingdomsatwar.note.poor", Coins.format(option.price())));
                }
                RealmState.Pact pact = state.pact(realm, id);
                pact.setTreaty(offer == Offer.TRADE ? RealmState.Treaty.TRADE : RealmState.Treaty.ALLIANCE);
                pact.setSince(now);
                state.save(level);
                agreed(level, player, envoy);
                Goodwill.add(level, realm, id, offer == Offer.ALLIANCE ? ALLIANCE_JOY : TRADE_JOY);
                if (offer == Offer.ALLIANCE) {
                    Achievements.grant(player, "kingdoms/alliance");
                }
                return Result.ok(Component.translatable(offer == Offer.TRADE ? "diplomacy.kingdomsatwar.done.trade" : "diplomacy.kingdomsatwar.done.alliance",
                        realm.shortName(), offer == Offer.TRADE ? TRADE_DISCOUNT : ALLIANCE_DISCOUNT));
            }
            case AID -> {
                RealmState.Pact pact = state.pact(realm, id);
                int sent = sendAid(level, player, envoy, realm);
                if (sent <= 0) {
                    return Result.fail(Component.translatable("diplomacy.kingdomsatwar.note.unavailable"));
                }
                if (io.github.sirschrolli.kingdomsatwar.war.feud.Feuds.favour(level, realm, id, true)) {
                    player.sendSystemMessage(Component.translatable("feud.kingdomsatwar.favour.used", realm.shortName()).withStyle(ChatFormatting.GRAY));
                } else {
                    pact.setAidAt(now);
                }
                state.save(level);
                return Result.ok(Component.translatable("diplomacy.kingdomsatwar.done.aid", sent, realm.shortName()));
            }
            case EXCHANGE -> {
                List<ItemStack> paroles = paroles(player, realm);
                List<CompoundTag> captives = state.prisoners(realm, id);
                int swapped = 0;
                while (!paroles.isEmpty() && !captives.isEmpty()) {
                    paroles.removeFirst().shrink(1);
                    if (release(level, captives.removeFirst(), player, envoy.body().position()) != null) {
                        swapped++;
                    }
                    paroles = paroles(player, realm);
                }
                state.save(level);
                return Result.ok(Component.translatable("diplomacy.kingdomsatwar.done.exchange", swapped));
            }
            case RANSOM -> {
                int amount = 0;
                int count = 0;
                for (ItemStack stack : paroles(player, realm)) {
                    while (!stack.isEmpty()) {
                        amount += ransom(realm, ParoleItem.role(stack));
                        stack.shrink(1);
                        count++;
                    }
                }
                Coins.give(player, amount);
                return Result.ok(Component.translatable("diplomacy.kingdomsatwar.done.ransom", count, Coins.format(amount)));
            }
            case BUYBACK -> {
                List<CompoundTag> captives = state.prisoners(realm, id);
                if (captives.isEmpty() || !Coins.pay(player, option.price())) {
                    return Result.fail(Component.translatable("diplomacy.kingdomsatwar.note.poor", Coins.format(option.price())));
                }
                CompoundTag tag = captives.removeFirst();
                state.save(level);
                SoldierEntity soldier = release(level, tag, player, envoy.body().position());
                return Result.ok(Component.translatable("diplomacy.kingdomsatwar.done.buyback",
                        soldier != null ? soldier.getDisplayName() : Component.literal(captiveName(tag))));
            }
        }
        return Result.fail(Component.translatable("diplomacy.kingdomsatwar.note.unavailable"));
    }

    /** Die Antwort auf ein Angebot. */
    public record Result(boolean success, Component message) {
        public static Result ok(Component message) {
            return new Result(true, message);
        }

        public static Result fail(Component message) {
            return new Result(false, message);
        }
    }

    /** Ein Vertrag ist geschlossen: Siegel und Fortschritt. */
    private static void agreed(ServerLevel level, ServerPlayer player, Partner envoy) {
        level.playSound(null, envoy.body().blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.NEUTRAL, 1.0f, 0.9f);
        level.playSound(null, envoy.body().blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6f, 1.3f);
        envoy.bow();
        Achievements.grant(player, "kingdoms/envoy");
    }

    // =====================================================================================
    // Gefangene
    // =====================================================================================

    /** Die Ehrenworte dieses Reichs im Inventar (die Stapel selbst). */
    public static List<ItemStack> paroles(Player player, Realm realm) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(Envoys.PAROLE.get()) && realm.id().equals(ParoleItem.realm(stack))) {
                out.add(stack);
            }
        }
        return out;
    }

    private static int ransomFor(Player player, Realm realm) {
        int sum = 0;
        for (ItemStack stack : paroles(player, realm)) {
            sum += ransom(realm, ParoleItem.role(stack)) * stack.getCount();
        }
        return sum;
    }

    /** Der Name eines Gefangenen (aus seinen gespeicherten Daten). */
    public static String captiveName(CompoundTag soldier) {
        String name = soldier.getStringOr("PersonalName", "");
        return name.isEmpty() ? "?" : name;
    }

    /**
     * Ein eigener Soldat fällt gegen einen Krieger eines Reichs: Vielleicht gerät er in Gefangenschaft (statt zu sterben) – mit allem,
     * was er ist und trägt; beim Gesandten des Reichs kann man ihn auslösen. Gibt {@code true} zurück, wenn er gefangen ist.
     */
    public static boolean capture(ServerLevel level, SoldierEntity soldier, DamageSource source) {
        if (soldier.getOwnerId() == null || !(source.getEntity() instanceof RealmWarriorEntity warrior) || soldier.isMercenary()
                || level.getRandom().nextFloat() >= CAPTURE_CHANCE) {
            return false;
        }
        imprison(level, soldier, warrior.realm());
        return true;
    }

    /** Das Reich nimmt den Soldaten gefangen (gespeichert mit allem, was er ist; er verschwindet aus der Welt). */
    public static void imprison(ServerLevel level, SoldierEntity soldier, Realm realm) {
        UUID owner = soldier.getOwnerId();
        if (owner == null) {
            return;
        }
        soldier.setHealth(soldier.getMaxHealth() * 0.5f);
        soldier.clearFire();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        soldier.saveWithoutId(out);
        CompoundTag tag = out.buildResult();
        tag.putString("id", EntityType.getKey(soldier.getType()).toString());
        RealmState state = RealmState.of(level);
        List<CompoundTag> captives = state.prisoners(realm, owner);
        captives.add(tag);
        while (captives.size() > MAX_PRISONERS) {
            captives.removeFirst();
        }
        state.save(level);
        Component name = soldier.getDisplayName();
        soldier.discard();
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("diplomacy.kingdomsatwar.captured", name, realm.displayName())
                    .withStyle(ChatFormatting.GOLD));
        }
        KingdomsAtWar.LOGGER.info("{} gefangen von {}", name.getString(), realm.id());
    }

    /** Ein Gefangener kommt frei: Er steht bei {@code at} und folgt seinem Herrn. */
    public static @Nullable SoldierEntity release(ServerLevel level, CompoundTag tag, ServerPlayer owner, Vec3 at) {
        Entity entity = EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag), level,
                new net.minecraft.world.entity.EntitySpawnRequest(EntitySpawnReason.LOAD, true)).orElse(null);
        if (!(entity instanceof SoldierEntity soldier)) {
            return null;
        }
        if (level.getEntity(soldier.getUUID()) != null) {
            soldier.setUUID(UUID.randomUUID());
        }
        soldier.snapTo(at.x + level.getRandom().nextGaussian() * 0.8, at.y, at.z + level.getRandom().nextGaussian() * 0.8,
                level.getRandom().nextFloat() * 360.0f, 0.0f);
        soldier.setOwner(owner);
        soldier.setMode(SoldierEntity.MODE_FOLLOW, null);
        level.addFreshEntity(soldier);
        io.github.sirschrolli.kingdomsatwar.army.ArmyRoster.enlist(level.getServer(), owner.getUUID(), soldier.getUUID());
        level.playSound(null, soldier.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.NEUTRAL, 1.0f, 1.0f);
        return soldier;
    }

    // =====================================================================================
    // Waffenhilfe
    // =====================================================================================

    /** Die Waffenhilfe eines Verbündeten: ein paar Krieger, die einen Tag lang folgen. Gibt zurück, wie viele es sind. */
    public static int sendAid(ServerLevel level, ServerPlayer player, Partner partner, Realm realm) {
        net.minecraft.world.entity.Entity envoy = partner.body();
        int count = aidSize(level, realm, player.getUUID());
        List<WarriorRole> roles = new ArrayList<>(List.of(WarriorRole.FOOTMAN,
                realm.has(Realm.Trait.CAVALRY) ? WarriorRole.LANCER : Muster.favourites(realm).getFirst(),
                realm.has(Realm.Trait.MARKSMEN) ? WarriorRole.LONGBOWMAN : WarriorRole.CROSSBOWMAN, WarriorRole.HEALER, WarriorRole.HALBERDIER, WarriorRole.ARCHER));
        long until = level.getGameTime() + AID_TIME;
        int sent = 0;
        for (int i = 0; i < count; i++) {
            RealmWarriorEntity warrior = ModEntities.REALM_WARRIORS.get(roles.get(i % roles.size())).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (warrior == null) {
                continue;
            }
            warrior.setRealm(realm);
            double angle = i * Math.PI * 2.0 / count;
            warrior.snapTo(envoy.getX() + Math.cos(angle) * 1.5, envoy.getY(), envoy.getZ() + Math.sin(angle) * 1.5, envoy.getYRot(), 0.0f);
            warrior.finalizeSpawn(level, level.getCurrentDifficultyAt(warrior.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
            warrior.escort(player, until);
            warrior.setPersistenceRequired();
            level.addFreshEntity(warrior);
            sent++;
        }
        return sent;
    }

    // =====================================================================================
    // Der Gesandte am Hof
    // =====================================================================================

    /** Steht am Hof kein Gesandter, kommt einer – wenn die Burg nicht erobert ist, der Herrscher lebt und niemand im Saal zusieht. */
    public static void ensureEnvoy(ServerLevel level, RealmCastlePiece piece) {
        Realm realm = piece.realm();
        RealmState state = RealmState.of(level);
        if (state.isConquered(realm) || state.isLordFallen(realm)) {
            return;
        }
        long gone = state.envoyGone(realm);
        if (gone > 0L && level.getGameTime() - gone < DAY) {
            return;
        }
        BlockPos spot = piece.world(piece.plan().envoy());
        if (!level.isPositionEntityTicking(spot)
                || !level.getEntitiesOfClass(RealmEnvoyEntity.class, AABB.of(piece.getBoundingBox()).inflate(8.0)).isEmpty()
                || level.getNearestPlayer(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 16.0, p -> !p.isSpectator()) != null) {
            return;
        }
        spawnEnvoy(level, piece);
    }

    /** Setzt den Gesandten an seinen Platz im Thronsaal (auch beim Bau der Burg). */
    public static @Nullable RealmEnvoyEntity spawnEnvoy(net.minecraft.world.level.ServerLevelAccessor level, RealmCastlePiece piece) {
        RealmEnvoyEntity envoy = Envoys.REALM_ENVOY.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (envoy == null) {
            return null;
        }
        BlockPos spot = piece.world(piece.plan().envoy());
        float yaw = piece.southYaw();
        envoy.setRealm(piece.realm());
        envoy.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0.0f);
        envoy.setYHeadRot(yaw);
        envoy.setYBodyRot(yaw);
        envoy.setHome(spot);
        envoy.setPersistenceRequired();
        level.addFreshEntityWithPassengers(envoy);
        return envoy;
    }
}
