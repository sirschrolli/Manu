package io.github.sirschrolli.kingdomsatwar.war;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownView;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Die Reiche der Spieler (seit 3.0.3). Jede Siedlung mit Stadtbanner ist ein Reich; ihr Herr verhandelt am Banner – im Stadtfenster
 * unter „Reiche“ – mit den Herren der anderen:
 * <ul>
 * <li><b>Bündnis</b> (einer bietet es an, der andere nimmt an): Ihre Heere kämpfen Seite an Seite.</li>
 * <li><b>Fehde</b> (wird angesagt, ein Herold ruft sie im ganzen Land aus): Ihre Soldaten greifen einander an – die Spieler selbst nur,
 *     wo Spieler gegen Spieler erlaubt ist –, und die Wachen melden den Feind im Land.</li>
 * <li><b>Frieden</b> (einer bittet darum, der andere nimmt an): Danach ruht die Fehde drei Tage (Waffenruhe).</li>
 * <li><b>Lehnseid</b> (der künftige Vasall bietet ihn an, auch um eine Fehde zu beenden): Der Vasall zahlt jeden Tag Tribut nach der
 *     Größe seiner Siedlung und folgt seinem Lehnsherrn – dessen Verbündete und Feinde sind auch seine, mit anderen verhandelt er
 *     nicht selbst. Der Lehnsherr kann ihn freilassen; sagt der Vasall sich los, ist das Lehnsbruch und heißt Fehde.</li>
 * </ul>
 * Wer dieselbe Siedlung regiert (Herr und Mitregenten) oder unter demselben Lehnsherrn steht, gehört zusammen. Verhandeln darf nur der
 * Herr; Angebote gelten fünf Minuten und lassen sich auch im Chat annehmen ({@code /kaw reich annehmen}).
 */
public final class PlayerRealms {
    /** So lange gilt ein Angebot (Ticks): fünf Minuten. */
    public static final long OFFER_TIME = 6000L;
    /** So lange ruht nach einem Frieden die Fehde (Ticks): drei Tage. */
    public static final long TRUCE = 3L * 24000L;
    /** Höchstens so viele Tage Tribut stehen aus. */
    public static final int MAX_DEBT_DAYS = 7;
    /** So viele Reiche zeigt das Fenster höchstens. */
    public static final int MAX_ROWS = 24;

    private PlayerRealms() {}

    /** Wie zwei Spieler (oder Siedlungen) zueinander stehen. */
    public enum Relation { SAME, ALLIED, NEUTRAL, ENEMY }

    /** Wie ein anderes Reich zum eigenen steht – für das Fenster und den Grenztitel. */
    public enum Standing {
        PEACE, TRUCE, ALLIANCE, WAR, VASSAL, LIEGE, FELLOW;

        public String id() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Was ein Herr dem anderen anbietet (der nimmt an oder lehnt ab). Beim Lehnseid wird der Anbietende Vasall. */
    public enum Proposal {
        ALLIANCE, PEACE, FEALTY;

        public String id() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Was der Herr im Fenster tun kann. */
    public enum Action {
        ALLIANCE, WAR, PEACE, FEALTY, ACCEPT, DECLINE, DISSOLVE, RELEASE, RENOUNCE;

        public int bit() {
            return 1 << this.ordinal();
        }

        public String id() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Was aus einer Handlung wurde (für den Hinweis im Fenster). */
    public record Result(boolean success, Component message) {}

    private record Offer(UUID from, UUID to, Proposal proposal, long expires) {
        boolean between(UUID x, UUID y) {
            return this.from.equals(x) && this.to.equals(y) || this.from.equals(y) && this.to.equals(x);
        }
    }

    /** Offene Angebote (nicht gespeichert – sie gelten nur fünf Minuten). */
    private static final List<Offer> OFFERS = new ArrayList<>();

    // =====================================================================================
    // Wer zu wem gehört
    // =====================================================================================

    /** Das Reich eines Spielers: die Siedlung, die er (als Herr oder Mitregent) regiert, wenn sie ein Banner hat. */
    public static @Nullable Town realmOf(MinecraftServer server, @Nullable UUID player) {
        if (player == null) {
            return null;
        }
        Town town = Towns.of(server).ruledBy(player);
        return town != null && town.hasBanner() ? town : null;
    }

    /** Die oberste Siedlung: ihr Lehnsherr – oder sie selbst. */
    static UUID top(LordBonds bonds, UUID town) {
        LordBonds.Fealty fealty = bonds.fealty(town);
        return fealty == null ? town : fealty.liege();
    }

    /** Wie zwei Siedlungen zueinander stehen. Ein Lehen gehört zu seinem Herrn: dessen Bündnisse und Fehden gelten auch für es. */
    public static Relation between(LordBonds bonds, UUID a, UUID b) {
        if (a.equals(b)) {
            return Relation.SAME;
        }
        UUID ta = top(bonds, a);
        UUID tb = top(bonds, b);
        if (ta.equals(tb)) {
            return Relation.SAME;
        }
        LordBonds.Kind kind = bonds.kind(ta, tb);
        return kind == LordBonds.Kind.ALLIANCE ? Relation.ALLIED : kind == LordBonds.Kind.WAR ? Relation.ENEMY : Relation.NEUTRAL;
    }

    /** Wie zwei Spieler zueinander stehen (über ihre Reiche; wer keines hat, ist neutral). */
    public static Relation relation(MinecraftServer server, @Nullable UUID a, @Nullable UUID b) {
        if (a == null || b == null) {
            return Relation.NEUTRAL;
        }
        if (a.equals(b)) {
            return Relation.SAME;
        }
        Town ta = realmOf(server, a);
        Town tb = realmOf(server, b);
        if (ta == null || tb == null) {
            return Relation.NEUTRAL;
        }
        return between(LordBonds.of(server), ta.id(), tb.id());
    }

    /** Gehören die beiden zusammen (dieselbe Siedlung, verbündet, unter demselben Lehnsherrn)? */
    public static boolean friends(MinecraftServer server, @Nullable UUID a, @Nullable UUID b) {
        Relation relation = relation(server, a, b);
        return relation == Relation.SAME || relation == Relation.ALLIED;
    }

    /** Liegen ihre Reiche in Fehde? */
    public static boolean enemies(MinecraftServer server, @Nullable UUID a, @Nullable UUID b) {
        return relation(server, a, b) == Relation.ENEMY;
    }

    /** Wem ein Wesen dient: ein Spieler sich selbst, ein Soldat (oder ein gezähmtes Tier) seinem Herrn – sonst {@code null}. */
    public static @Nullable UUID lordOf(Entity entity) {
        if (entity instanceof Player player) {
            return player.getUUID();
        }
        if (entity instanceof OwnableEntity ownable && ownable.getOwnerReference() != null) {
            return ownable.getOwnerReference().getUUID();
        }
        return null;
    }

    /** Wie das Reich {@code other} zum Reich {@code mine} steht. */
    public static Standing standing(LordBonds bonds, UUID mine, UUID other, long now) {
        LordBonds.Fealty my = bonds.fealty(mine);
        LordBonds.Fealty their = bonds.fealty(other);
        if (my != null && my.liege().equals(other)) {
            return Standing.LIEGE;
        }
        if (their != null && their.liege().equals(mine)) {
            return Standing.VASSAL;
        }
        UUID tm = top(bonds, mine);
        UUID to = top(bonds, other);
        if (tm.equals(to)) {
            return Standing.FELLOW;
        }
        LordBonds.Kind kind = bonds.kind(tm, to);
        if (kind == LordBonds.Kind.ALLIANCE) {
            return Standing.ALLIANCE;
        }
        if (kind == LordBonds.Kind.WAR) {
            return Standing.WAR;
        }
        return bonds.truceUntil(tm, to) > now ? Standing.TRUCE : Standing.PEACE;
    }

    /** Bestimmt ein Lehnsherr, was zwischen beiden gilt (einer von beiden ist Vasall eines Dritten)? */
    static boolean derived(LordBonds bonds, UUID mine, UUID other) {
        return !top(bonds, mine).equals(mine) || !top(bonds, other).equals(other);
    }

    // =====================================================================================
    // Was geht
    // =====================================================================================

    /** Warum der Herr von {@code mine} das gegenüber {@code other} nicht tun kann ({@code null}: er kann). Der Schlüssel des Grunds. */
    static @Nullable String refusal(LordBonds bonds, UUID mine, UUID other, Action action, long now) {
        boolean free = bonds.fealty(mine) == null;
        boolean theirsFree = bonds.fealty(other) == null;
        Standing standing = standing(bonds, mine, other, now);
        return switch (action) {
            case RELEASE -> standing == Standing.VASSAL ? null : "standing";
            case RENOUNCE -> standing == Standing.LIEGE ? null : "standing";
            case ACCEPT, DECLINE -> "standing";
            default -> {
                if (!free) {
                    yield "vassal";          // ein Vasall verhandelt nicht selbst
                }
                if (!theirsFree) {
                    yield "their_liege";     // mit einem Vasallen verhandelt man über seinen Lehnsherrn
                }
                yield switch (action) {
                    case ALLIANCE -> standing == Standing.PEACE || standing == Standing.TRUCE ? null : "standing";
                    case WAR -> standing == Standing.TRUCE ? "truce" : standing == Standing.PEACE ? null : "standing";
                    case PEACE -> standing == Standing.WAR ? null : "standing";
                    case DISSOLVE -> standing == Standing.ALLIANCE ? null : "standing";
                    case FEALTY -> !bonds.vassalsOf(mine).isEmpty() ? "has_vassals" : null;
                    default -> "standing";
                };
            }
        };
    }

    private static @Nullable Offer offer(UUID from, UUID to, long now) {
        OFFERS.removeIf(o -> o.expires() <= now);
        for (Offer offer : OFFERS) {
            if (offer.from().equals(from) && offer.to().equals(to)) {
                return offer;
            }
        }
        return null;
    }

    /** Warum {@code acceptor} das Angebot von {@code proposer} jetzt nicht annehmen kann ({@code null}: er kann). */
    private static @Nullable String unacceptable(LordBonds bonds, UUID acceptor, UUID proposer, Proposal proposal, long now) {
        return switch (proposal) {
            case ALLIANCE -> refusal(bonds, acceptor, proposer, Action.ALLIANCE, now);
            case PEACE -> refusal(bonds, acceptor, proposer, Action.PEACE, now);
            // der Anbietende wird Vasall: er muss es noch können, und der Annehmende darf selbst keinem Herrn dienen
            case FEALTY -> bonds.fealty(acceptor) != null ? "vassal" : refusal(bonds, proposer, acceptor, Action.FEALTY, now);
        };
    }

    /** Was der Herr von {@code mine} gegenüber {@code other} gerade tun kann (Bits von {@link Action}); Mitregenten nichts. */
    public static int actions(MinecraftServer server, Town mine, Town other, UUID viewer) {
        if (!mine.owner().equals(viewer)) {
            return 0;
        }
        LordBonds bonds = LordBonds.of(server);
        long now = server.overworld().getGameTime();
        Offer incoming = offer(other.id(), mine.id(), now);
        if (incoming != null) {
            return Action.ACCEPT.bit() | Action.DECLINE.bit();
        }
        if (offer(mine.id(), other.id(), now) != null) {
            return 0;   // er wartet auf Antwort
        }
        int bits = 0;
        for (Action action : Action.values()) {
            if (action != Action.ACCEPT && action != Action.DECLINE && refusal(bonds, mine.id(), other.id(), action, now) == null) {
                bits |= action.bit();
            }
        }
        return bits;
    }

    // =====================================================================================
    // Handeln (am Stadtbanner, im Fenster – oder Annehmen im Chat)
    // =====================================================================================

    /** Der Herr von {@code mine} tut etwas gegenüber dem Reich {@code otherId}. */
    public static Result act(ServerPlayer lord, Town mine, UUID otherId, Action action) {
        MinecraftServer server = lord.level().getServer();
        if (!mine.owner().equals(lord.getUUID())) {
            return fail("not_lord");
        }
        Town other = Towns.of(server).byId(otherId);
        if (other == null || !other.hasBanner() || other.id().equals(mine.id())) {
            return fail("gone");
        }
        LordBonds bonds = LordBonds.of(server);
        long now = server.overworld().getGameTime();
        switch (action) {
            case ACCEPT -> {
                Offer offer = offer(other.id(), mine.id(), now);
                if (offer == null) {
                    return fail("no_offer");
                }
                OFFERS.remove(offer);
                String refusal = unacceptable(bonds, mine.id(), other.id(), offer.proposal(), now);
                return refusal != null ? fail(refusal) : conclude(server, bonds, mine, other, offer.proposal(), now);
            }
            case DECLINE -> {
                Offer offer = offer(other.id(), mine.id(), now);
                if (offer == null) {
                    return fail("no_offer");
                }
                OFFERS.remove(offer);
                tell(server, other, Component.translatable("lords.kingdomsatwar.declined." + offer.proposal().id(), name(mine))
                        .withStyle(ChatFormatting.GRAY));
                return new Result(true, Component.translatable("lords.kingdomsatwar.done.declined", name(other)));
            }
            default -> {
            }
        }
        String refusal = refusal(bonds, mine.id(), other.id(), action, now);
        if (refusal != null) {
            return fail(refusal);
        }
        return switch (action) {
            case ALLIANCE -> propose(server, bonds, mine, other, Proposal.ALLIANCE, now);
            case PEACE -> propose(server, bonds, mine, other, Proposal.PEACE, now);
            case FEALTY -> propose(server, bonds, mine, other, Proposal.FEALTY, now);
            case WAR -> {
                bonds.set(mine.id(), other.id(), LordBonds.Kind.WAR, now);
                OFFERS.removeIf(o -> o.between(mine.id(), other.id()));
                bonds.save(server);
                herald(server, "feud", mine, other, ChatFormatting.RED);
                Achievements.grant(lord, "kingdoms/feud");
                yield new Result(true, Component.translatable("lords.kingdomsatwar.done.war", name(other)));
            }
            case DISSOLVE -> {
                bonds.set(mine.id(), other.id(), null, now);
                bonds.save(server);
                herald(server, "dissolved", mine, other, ChatFormatting.GRAY);
                yield new Result(true, Component.translatable("lords.kingdomsatwar.done.dissolved", name(other)));
            }
            case RELEASE -> {
                LordBonds.Fealty fealty = bonds.release(other.id());
                if (fealty != null && fealty.due() > 0) {
                    Coins.give(lord, fealty.due());   // was schon gezahlt war, bekommt er noch
                }
                bonds.save(server);
                herald(server, "released", mine, other, ChatFormatting.GOLD);
                yield new Result(true, Component.translatable("lords.kingdomsatwar.done.released", name(other)));
            }
            case RENOUNCE -> {
                bonds.release(mine.id());
                bonds.set(mine.id(), other.id(), LordBonds.Kind.WAR, now);
                bonds.save(server);
                herald(server, "renounced", mine, other, ChatFormatting.RED);
                yield new Result(true, Component.translatable("lords.kingdomsatwar.done.renounced", name(other)));
            }
            default -> fail("standing");
        };
    }

    private static Result propose(MinecraftServer server, LordBonds bonds, Town mine, Town other, Proposal proposal, long now) {
        // hat der andere schon dasselbe angeboten (Bündnis, Frieden), gilt es gleich
        Offer theirs = offer(other.id(), mine.id(), now);
        if (theirs != null && theirs.proposal() == proposal && proposal != Proposal.FEALTY) {
            OFFERS.remove(theirs);
            return conclude(server, bonds, mine, other, proposal, now);
        }
        OFFERS.removeIf(o -> o.from().equals(mine.id()) && o.to().equals(other.id()));
        OFFERS.add(new Offer(mine.id(), other.id(), proposal, now + OFFER_TIME));
        ServerPlayer them = server.getPlayerList().getPlayer(other.owner());
        if (them != null) {
            them.sendSystemMessage(offerMessage(mine, proposal));
            sound(them, net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BOOK_PAGE_TURN), 1.0f, 0.9f);
        }
        return new Result(true, Component.translatable("lords.kingdomsatwar.done.offered." + proposal.id(), name(other)));
    }

    /** Das Angebot gilt: Bündnis, Frieden oder Lehnseid (dann wird {@code proposer} Vasall von {@code acceptor}). */
    private static Result conclude(MinecraftServer server, LordBonds bonds, Town acceptor, Town proposer, Proposal proposal, long now) {
        switch (proposal) {
            case ALLIANCE -> {
                bonds.set(acceptor.id(), proposer.id(), LordBonds.Kind.ALLIANCE, now);
                herald(server, "alliance", proposer, acceptor, ChatFormatting.GREEN);
                grant(server, acceptor, "kingdoms/lords_alliance");
                grant(server, proposer, "kingdoms/lords_alliance");
            }
            case PEACE -> {
                bonds.set(acceptor.id(), proposer.id(), null, now);
                bonds.truce(acceptor.id(), proposer.id(), now + TRUCE);
                herald(server, "peace", proposer, acceptor, ChatFormatting.AQUA);
            }
            case FEALTY -> {
                // was zwischen beiden galt, endet; was der neue Vasall mit anderen hatte, auch – er folgt jetzt seinem Herrn
                for (LordBonds.Bond bond : bonds.bonds()) {
                    if (bond.involves(proposer.id())) {
                        bonds.set(bond.a(), bond.b(), null, now);
                    }
                }
                bonds.swear(proposer.id(), acceptor.id(), now, day(server));
                herald(server, "fealty", proposer, acceptor, ChatFormatting.GOLD);
                grant(server, acceptor, "kingdoms/liege");
            }
        }
        OFFERS.removeIf(o -> o.between(acceptor.id(), proposer.id()));
        bonds.save(server);
        tell(server, proposer, Component.translatable("lords.kingdomsatwar.accepted." + proposal.id(), name(acceptor)).withStyle(ChatFormatting.GREEN));
        return new Result(true, Component.translatable("lords.kingdomsatwar.done.concluded." + proposal.id(), name(proposer)));
    }

    private static Result fail(String reason) {
        return new Result(false, Component.translatable("lords.kingdomsatwar.refused." + reason));
    }

    private static void grant(MinecraftServer server, Town town, String advancement) {
        ServerPlayer lord = server.getPlayerList().getPlayer(town.owner());
        if (lord != null) {
            Achievements.grant(lord, advancement);
        }
    }

    /** Der Name eines Reichs (mit seinem Herrn beim Darüberfahren). */
    public static MutableComponent name(Town town) {
        return Component.literal(town.name()).withStyle(style -> style.withBold(true)
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("lords.kingdomsatwar.lord_of", town.ownerName()))));
    }

    /** Dem Herrn eines Reichs etwas sagen (wenn er da ist). */
    private static void tell(MinecraftServer server, Town town, Component message) {
        ServerPlayer lord = server.getPlayerList().getPlayer(town.owner());
        if (lord != null) {
            lord.sendSystemMessage(message);
        }
    }

    /** Ein Herold ruft im ganzen Land aus, was zwischen zwei Reichen geschah. */
    private static void herald(MinecraftServer server, String what, Town a, Town b, ChatFormatting color) {
        Component message = Component.translatable("lords.kingdomsatwar.herald." + what, name(a), name(b)).withStyle(color);
        server.getPlayerList().broadcastSystemMessage(message, false);
        boolean feud = what.equals("feud") || what.equals("renounced");
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sound(player, feud ? SoundEvents.RAID_HORN : SoundEvents.NOTE_BLOCK_BELL, feud ? 0.35f : 0.6f, feud ? 1.0f : 0.8f);
        }
    }

    /** Ein Klang nur für diesen Spieler (an seinem Ohr). */
    private static void sound(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound, float volume, float pitch) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(sound, SoundSource.PLAYERS, player.getX(),
                player.getEyeY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
    }

    /** Das Angebot im Chat, mit Annehmen und Ablehnen zum Anklicken. */
    private static Component offerMessage(Town from, Proposal proposal) {
        String id = from.id().toString();
        MutableComponent accept = Component.translatable("lords.kingdomsatwar.accept").withStyle(style -> style.withColor(ChatFormatting.GREEN)
                .withBold(true).withClickEvent(new ClickEvent.RunCommand("/kaw reich annehmen " + id))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("lords.kingdomsatwar.accept_hint." + proposal.id()))));
        MutableComponent decline = Component.translatable("lords.kingdomsatwar.decline").withStyle(style -> style.withColor(ChatFormatting.RED)
                .withBold(true).withClickEvent(new ClickEvent.RunCommand("/kaw reich ablehnen " + id)));
        return Component.translatable("lords.kingdomsatwar.offer." + proposal.id(), name(from), Component.literal(from.ownerName()))
                .withStyle(ChatFormatting.YELLOW).append(" ").append(accept).append(" ").append(decline);
    }

    // =====================================================================================
    // Tribut
    // =====================================================================================

    /** Was ein Vasall am Tag zahlt (Bronze): nach der Größe seiner Siedlung, vom Lager 3 bis zur Stadt 18 (2 Silber). */
    public static int tribute(Town vassal) {
        return tribute(vassal.tier());
    }

    /** Wie oben, nach der Stufe der Siedlung (auch fürs Fenster). */
    public static int tribute(io.github.sirschrolli.kingdomsatwar.economy.town.TownTier tier) {
        return switch (tier) {
            case CAMP -> 3;
            case HAMLET -> 6;
            case VILLAGE -> 9;
            case MARKET_TOWN -> 14;
            case CITY -> 18;
        };
    }

    /** Der wievielte Tag es ist (für den Tribut). */
    public static long day(MinecraftServer server) {
        return Math.floorDiv(server.overworld().getOverworldClockTime(), 24000L);
    }

    /**
     * Alle fünf Sekunden: Jeder neue Tag erhöht die Schuld eines Vasallen um seinen Tribut (höchstens eine Woche). Ist er da, zahlt er
     * sie aus seinem Geldbeutel, so weit es reicht; ist der Lehnsherr da, bekommt er, was gezahlt ist. Lehen, deren Siedlung es nicht
     * mehr gibt, enden. Auch alte Waffenruhen werden vergessen.
     */
    public static void tick(ServerLevel overworld) {
        MinecraftServer server = overworld.getServer();
        LordBonds bonds = LordBonds.of(server);
        boolean changed = bonds.expireTruces(overworld.getGameTime());
        Towns towns = Towns.of(server);
        long day = day(server);
        for (LordBonds.Fealty fealty : bonds.fealties()) {
            Town vassal = towns.byId(fealty.vassal());
            Town liege = towns.byId(fealty.liege());
            if (vassal == null || liege == null || !vassal.hasBanner() || !liege.hasBanner()) {
                bonds.release(fealty.vassal());
                changed = true;
                continue;
            }
            int tribute = tribute(vassal);
            if (day > fealty.day()) {
                long days = Math.min(MAX_DEBT_DAYS, day - fealty.day());
                fealty.setOwed((int) Math.min((long) tribute * MAX_DEBT_DAYS, fealty.owed() + days * tribute));
                fealty.setDay(day);
                changed = true;
            }
            ServerPlayer payer = server.getPlayerList().getPlayer(vassal.owner());
            if (fealty.owed() > 0 && payer != null && !payer.isSpectator() && !payer.hasInfiniteMaterials()) {
                int pay = Math.min(fealty.owed(), Coins.total(payer));
                if (pay > 0 && Coins.pay(payer, pay)) {
                    fealty.setOwed(fealty.owed() - pay);
                    fealty.setDue(fealty.due() + pay);
                    payer.sendSystemMessage(Component.translatable("lords.kingdomsatwar.tribute.paid", Coins.format(pay), name(liege))
                            .withStyle(ChatFormatting.GOLD));
                    changed = true;
                }
            }
            ServerPlayer receiver = server.getPlayerList().getPlayer(liege.owner());
            if (fealty.due() > 0 && receiver != null) {
                int due = fealty.due();
                Coins.give(receiver, due);
                fealty.setDue(0);
                receiver.sendSystemMessage(Component.translatable("lords.kingdomsatwar.tribute.received", Coins.format(due), name(vassal))
                        .withStyle(ChatFormatting.GOLD));
                sound(receiver, net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.CHAIN_PLACE), 0.7f, 1.4f);
                changed = true;
            }
        }
        if (changed) {
            bonds.save(server);
        }
    }

    /** Eine Siedlung gibt es nicht mehr: ihre Bündnisse, Fehden, Lehen und Angebote sind vergessen. */
    public static void forget(MinecraftServer server, UUID town) {
        LordBonds bonds = LordBonds.of(server);
        if (bonds.forget(town)) {
            bonds.save(server);
        }
        OFFERS.removeIf(o -> o.from().equals(town) || o.to().equals(town));
    }

    /** Für Tests: alle offenen Angebote vergessen. */
    public static void clearOffers() {
        OFFERS.clear();
    }

    // =====================================================================================
    // Für das Fenster
    // =====================================================================================

    /** Die anderen Reiche, wie sie zum Reich {@code mine} stehen – zuerst, wer etwas anbietet, dann Lehen, Fehden, Bündnisse. */
    public static List<TownView.LordView> rows(ServerPlayer viewer, Town mine) {
        MinecraftServer server = viewer.level().getServer();
        LordBonds bonds = LordBonds.of(server);
        long now = server.overworld().getGameTime();
        List<TownView.LordView> rows = new ArrayList<>();
        for (Town other : Towns.of(server).all()) {
            if (other.id().equals(mine.id()) || !other.hasBanner()) {
                continue;
            }
            Standing standing = standing(bonds, mine.id(), other.id(), now);
            Offer in = offer(other.id(), mine.id(), now);
            Offer out = offer(mine.id(), other.id(), now);
            int days = 0;
            if (standing == Standing.TRUCE) {
                days = (int) Math.max(1L, (bonds.truceUntil(top(bonds, mine.id()), top(bonds, other.id())) - now + 23999L) / 24000L);
            }
            LordBonds.Fealty fealty = standing == Standing.VASSAL ? bonds.fealty(other.id()) : standing == Standing.LIEGE ? bonds.fealty(mine.id()) : null;
            int tribute = fealty == null ? 0 : tribute(standing == Standing.VASSAL ? other : mine);
            int owed = fealty == null ? 0 : fealty.owed();
            boolean online = server.getPlayerList().getPlayer(other.owner()) != null;
            rows.add(new TownView.LordView(other.id().toString(), other.name(), other.ownerName(), other.tier().ordinal(), standing.ordinal(),
                    fealty == null && standing != Standing.FELLOW && derived(bonds, mine.id(), other.id()), in == null ? -1 : in.proposal().ordinal(),
                    out == null ? -1 : out.proposal().ordinal(),
                    days, tribute, owed, online, actions(server, mine, other, viewer.getUUID())));
        }
        rows.sort(Comparator.comparingInt((TownView.LordView row) -> row.incoming() >= 0 ? 0 : 1)
                .thenComparingInt(row -> switch (Standing.values()[row.standing()]) {
                    case LIEGE -> 0;
                    case VASSAL -> 1;
                    case WAR -> 2;
                    case ALLIANCE -> 3;
                    case FELLOW -> 4;
                    case TRUCE -> 5;
                    case PEACE -> 6;
                })
                .thenComparing(row -> row.name().toLowerCase(java.util.Locale.ROOT)));
        return rows.size() > MAX_ROWS ? List.copyOf(rows.subList(0, MAX_ROWS)) : rows;
    }

    // =====================================================================================
    // Befehl: /kaw reich (die eigenen Bande), /kaw reich annehmen|ablehnen <Reich> (aus dem Chat)
    // =====================================================================================

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("reich")
                .executes(context -> list(context.getSource().getPlayerOrException()))
                .then(Commands.literal("annehmen").then(Commands.argument("reich", StringArgumentType.word())
                        .executes(context -> answer(context.getSource().getPlayerOrException(), StringArgumentType.getString(context, "reich"),
                                Action.ACCEPT))))
                .then(Commands.literal("ablehnen").then(Commands.argument("reich", StringArgumentType.word())
                        .executes(context -> answer(context.getSource().getPlayerOrException(), StringArgumentType.getString(context, "reich"),
                                Action.DECLINE))));
    }

    private static int answer(ServerPlayer player, String id, Action action) {
        Town mine = realmOf(player.level().getServer(), player.getUUID());
        UUID other;
        try {
            other = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            other = null;
        }
        if (mine == null || other == null) {
            player.sendSystemMessage(Component.translatable("lords.kingdomsatwar.refused." + (mine == null ? "no_realm" : "gone"))
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        Result result = act(player, mine, other, action);
        player.sendSystemMessage(result.message().copy().withStyle(result.success() ? ChatFormatting.GREEN : ChatFormatting.RED));
        return result.success() ? 1 : 0;
    }

    private static int list(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Town mine = realmOf(server, player.getUUID());
        if (mine == null) {
            player.sendSystemMessage(Component.translatable("lords.kingdomsatwar.refused.no_realm").withStyle(ChatFormatting.RED));
            return 0;
        }
        List<TownView.LordView> rows = rows(player, mine);
        player.sendSystemMessage(Component.translatable("lords.kingdomsatwar.list.title", name(mine)).withStyle(ChatFormatting.GOLD));
        if (rows.isEmpty()) {
            player.sendSystemMessage(Component.translatable("lords.kingdomsatwar.list.none").withStyle(ChatFormatting.GRAY));
        }
        for (TownView.LordView row : rows) {
            Standing standing = Standing.values()[row.standing()];
            player.sendSystemMessage(Component.literal(" • ").append(Component.literal(row.name()).withStyle(ChatFormatting.BOLD))
                    .append(Component.literal(" (" + row.lord() + ") – ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("lords.kingdomsatwar.standing." + standing.id()).withStyle(color(standing))));
        }
        return 1;
    }

    /** Die Farbe eines Stands (Chat und Fenster). */
    public static ChatFormatting color(Standing standing) {
        return switch (standing) {
            case ALLIANCE, FELLOW -> ChatFormatting.DARK_GREEN;
            case WAR -> ChatFormatting.DARK_RED;
            case VASSAL, LIEGE -> ChatFormatting.GOLD;
            case TRUCE -> ChatFormatting.DARK_AQUA;
            case PEACE -> ChatFormatting.GRAY;
        };
    }
}
