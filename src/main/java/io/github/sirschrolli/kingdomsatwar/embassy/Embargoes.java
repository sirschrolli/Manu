package io.github.sirschrolli.kingdomsatwar.embassy;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Handelssperren (seit 2.0): Druck machen ohne Krieg. Wer einen Markt hat, kann gegen ein Reich eine Sperre verhängen; jeden Tag drückt es dort mehr, und jedes befreundete Reich, das mitmacht, hilft.
 * Nachts versuchen {@link Smugglers Schmuggler}, an der Siedlung vorbeizukommen. Ist der Druck voll, kommen Gesandte mit einer Truhe ({@link Embassies#givesIn}) und geben nach.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Embargoes {
    /** So viel drückt die Sperre jeden Tag, so viel mehr mit jedem Reich, das mitmacht, und so viel mehr oder weniger bei armen und bei Handelsreichen. */
    private static final int DAILY = 9;
    private static final int FRIEND = 6;
    private static final int POOR = 3;
    /** So viel Wohlwollen kostet es jeden Tag im gesperrten Reich, und wen man bittet, mitzumachen. */
    private static final int ANGER = 3;
    private static final int ASKED = -6;
    private static final int MOST = 2;

    private Embargoes() {}

    static @Nullable Embargo of(MinecraftServer server, UUID host, Realm realm) {
        return EmbassyBook.of(server).embargoes.stream().filter(embargo -> embargo.host.equals(host) && embargo.realm.equals(realm.id())).findFirst().orElse(null);
    }

    static List<Embargo> by(MinecraftServer server, UUID host) {
        return EmbassyBook.of(server).embargoes.stream().filter(embargo -> embargo.host.equals(host)).toList();
    }

    public static int pressure(MinecraftServer server, UUID host, Realm realm) {
        Embargo embargo = of(server, host, realm);
        return embargo == null ? -1 : embargo.pressure;
    }

    /** So viel kommt an einem Tag dazu. */
    static int daily(Embargo embargo) {
        Realm realm = embargo.target();
        return DAILY + FRIEND * embargo.friends.size() + (realm.has(Realm.Trait.POOR) ? POOR : 0) - (realm.has(Realm.Trait.TRADERS) || realm.has(Realm.Trait.RICH) ? POOR : 0);
    }

    // =====================================================================================
    // Die Angebote im Fenster des Gesandten
    // =====================================================================================

    /** Verhängen oder aufheben (beim Gesandten des Reichs selbst), mitmachen (bei den anderen). */
    public static void offers(ServerLevel level, ServerPlayer player, Realm realm, List<Diplomacy.Option> out) {
        MinecraftServer server = level.getServer();
        UUID id = player.getUUID();
        Embargo own = of(server, id, realm);
        if (own != null) {
            MutableComponent note = Component.translatable("embargo.kingdomsatwar.pressure", own.pressure, daily(own));
            if (!own.friends.isEmpty()) {
                note.append(" · ").append(Component.translatable("embargo.kingdomsatwar.friends", names(own.friends)));
            }
            out.add(new Diplomacy.Option(Diplomacy.Offer.EMBARGO_LIFT, 0, true, note));
            return;
        }
        for (Embargo embargo : by(server, id)) {
            if (!embargo.friends.contains(realm.id())) {
                Component why = Goodwill.friendly(level, realm, id) ? null : Component.translatable("embargo.kingdomsatwar.no.friend");
                out.add(new Diplomacy.Option(Diplomacy.Offer.EMBARGO_JOIN, 0, why == null, why != null ? why : Component.translatable("embargo.kingdomsatwar.join.note", embargo.target().shortName(), FRIEND)));
                return;
            }
        }
        Component why = null;
        Town town = Towns.of(server).byOwner(id);
        RealmState.Pact pact = RealmState.of(server.overworld()).pactIfPresent(realm, id);
        if (town == null || town.count(BuildingType.MARKET) == 0) {
            why = Component.translatable("embargo.kingdomsatwar.no.market");
        } else if (pact != null && (pact.treaty() != RealmState.Treaty.NONE || pact.tributary())) {
            why = Component.translatable("embargo.kingdomsatwar.no.treaty");
        } else if (by(server, id).size() >= MOST) {
            why = Component.translatable("embargo.kingdomsatwar.no.many", MOST);
        } else if (Wards.binds(level, realm, id)) {
            why = Component.translatable("embargo.kingdomsatwar.no.ward");
        }
        out.add(new Diplomacy.Option(Diplomacy.Offer.EMBARGO, 0, why == null, why != null ? why : Component.translatable("embargo.kingdomsatwar.note")));
    }

    private static Component names(List<String> realms) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < realms.size(); i++) {
            out.append(i == 0 ? "" : ", ").append(Realm.byId(realms.get(i)).shortName());
        }
        return out;
    }

    public static Diplomacy.Result act(ServerLevel level, ServerPlayer player, Diplomacy.Partner envoy, Diplomacy.Offer offer) {
        MinecraftServer server = level.getServer();
        EmbassyBook book = EmbassyBook.of(server);
        Realm realm = envoy.realm();
        UUID id = player.getUUID();
        switch (offer) {
            case EMBARGO -> {
                impose(level, id, realm);
                Achievements.grant(player, "kingdoms/embargo");
                player.sendSystemMessage(Component.translatable("embargo.kingdomsatwar.hint", realm.shortName()).withStyle(ChatFormatting.YELLOW));
                return Diplomacy.Result.ok(Component.translatable("embargo.kingdomsatwar.done", realm.shortName()));
            }
            case EMBARGO_LIFT -> {
                book.embargoes.removeIf(embargo -> embargo.host.equals(id) && embargo.realm.equals(realm.id()));
                EmbassyBook.save(server);
                Goodwill.add(level, realm, id, 5);
                envoy.bow();
                return Diplomacy.Result.ok(Component.translatable("embargo.kingdomsatwar.lifted", realm.shortName()));
            }
            case EMBARGO_JOIN -> {
                for (Embargo embargo : by(server, id)) {
                    if (!embargo.friends.contains(realm.id()) && !embargo.realm.equals(realm.id())) {
                        embargo.friends.add(realm.id());
                        EmbassyBook.save(server);
                        Goodwill.add(level, realm, id, ASKED);
                        envoy.bow();
                        return Diplomacy.Result.ok(Component.translatable("embargo.kingdomsatwar.joined", realm.shortName(), embargo.target().shortName()));
                    }
                }
            }
            default -> {
            }
        }
        return Diplomacy.Result.fail(Component.translatable("diplomacy.kingdomsatwar.note.unavailable"));
    }

    public static void impose(ServerLevel level, UUID host, Realm realm) {
        MinecraftServer server = level.getServer();
        long today = PlayerRealms.day(server);
        EmbassyBook.of(server).embargoes.add(new Embargo(host, realm.id(), 0, List.of(), today, -1L));
        EmbassyBook.save(server);
        Goodwill.add(level, realm, host, -12);
    }

    // =====================================================================================
    // Jeden Tag
    // =====================================================================================

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 100 != 53 || !server.tickRateManager().runsNormally()) {
            return;
        }
        long today = PlayerRealms.day(server);
        RealmState state = RealmState.of(server.overworld());
        for (Embargo embargo : List.copyOf(EmbassyBook.of(server).embargoes)) {
            Realm realm = embargo.target();
            ServerPlayer host = server.getPlayerList().getPlayer(embargo.host);
            if (state.atWar(realm, embargo.host) || state.isConquered(realm) || state.isLordFallen(realm)) {
                // (jetzt sprechen die Waffen – oder dort herrscht niemand mehr)
                end(server, embargo);
                continue;
            }
            if (embargo.counted < today) {
                // (höchstens drei Tage auf einmal: Wer lange nicht da war, hat auch niemanden überwacht)
                int days = (int) Math.min(3L, today - embargo.counted);
                embargo.counted = today;
                embargo.friends.removeIf(friend -> Goodwill.of(server.overworld(), Realm.byId(friend), embargo.host) < 0);
                int before = embargo.pressure;
                embargo.press(days * daily(embargo));
                Goodwill.add(server.overworld(), realm, embargo.host, -ANGER * days);
                EmbassyBook.save(server);
                if (host != null && before < Embargo.FULL) {
                    host.sendSystemMessage(Component.translatable(embargo.pressure >= Embargo.FULL ? "embargo.kingdomsatwar.full" : "embargo.kingdomsatwar.day", realm.shortName(), embargo.pressure)
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
            if (embargo.pressure >= Embargo.FULL && host != null) {
                Embassies.givesIn(host, realm);
            }
        }
    }

    /** Wie viele gerade nicht mit diesem Reich handeln (jeder, der es sperrt, und jedes Reich, das mitmacht). */
    public static int against(MinecraftServer server, Realm realm) {
        int sum = 0;
        for (Embargo embargo : EmbassyBook.of(server).embargoes) {
            sum += embargo.realm.equals(realm.id()) ? 1 + embargo.friends.size() : 0;
        }
        return sum;
    }

    /** Das gesperrte Reich ist daran (oder an etwas anderem) zerbrochen. */
    static void fell(MinecraftServer server, Realm old) {
        for (Embargo embargo : List.copyOf(EmbassyBook.of(server).embargoes)) {
            embargo.friends.remove(old.id());
            if (embargo.realm.equals(old.id())) {
                ServerPlayer host = server.getPlayerList().getPlayer(embargo.host);
                if (host != null) {
                    host.sendSystemMessage(Component.translatable("embargo.kingdomsatwar.broken", old.shortName()).withStyle(ChatFormatting.GOLD));
                }
                end(server, embargo);
            }
        }
    }

    private static void end(MinecraftServer server, Embargo embargo) {
        EmbassyBook.of(server).embargoes.remove(embargo);
        EmbassyBook.save(server);
    }

    /** Was das Reich bietet, damit die Sperre fällt: so viel Gold auf einmal … */
    static int gold(Realm realm) {
        return 2 * Diplomacy.alliancePrice(realm);
    }

    /** Das Reich hat nachgegeben; der Burgherr hat gewählt (0 Gold, 1 Tribut, 2 ein Bündnis). */
    static void yielded(ServerPlayer host, Realm realm, int option) {
        MinecraftServer server = host.level().getServer();
        ServerLevel overworld = server.overworld();
        RealmState state = RealmState.of(overworld);
        RealmState.Pact pact = state.pact(realm, host.getUUID());
        long now = overworld.getGameTime();
        switch (option) {
            case 0 -> Coins.give(host, gold(realm));
            case 1 -> {
                pact.setTributary(true);
                pact.setTributeFrom(now);
            }
            default -> {
                pact.setTreaty(RealmState.Treaty.ALLIANCE);
                pact.setSince(now);
                Goodwill.set(overworld, realm, host.getUUID(), 30);
            }
        }
        state.save(overworld);
        Embargo embargo = of(server, host.getUUID(), realm);
        if (embargo != null) {
            embargo.friends.forEach(friend -> Goodwill.add(overworld, Realm.byId(friend), host.getUUID(), 4));
            end(server, embargo);
        }
        Achievements.grant(host, "kingdoms/embargo_won");
    }

    // =====================================================================================
    // Abbrechen, prüfen, vorführen
    // =====================================================================================

    public static void press(MinecraftServer server, UUID host, Realm realm, int by) {
        Embargo embargo = of(server, host, realm);
        if (embargo != null) {
            embargo.press(by);
            EmbassyBook.save(server);
        }
    }

    /** Für Prüfungen: Ein Tag vergeht. */
    public static void age(MinecraftServer server, UUID host, Realm realm, int days) {
        Embargo embargo = of(server, host, realm);
        if (embargo != null) {
            embargo.counted -= days;
        }
    }

    public static void reset(MinecraftServer server) {
        EmbassyBook.of(server).embargoes.clear();
        EmbassyBook.save(server);
    }
}
