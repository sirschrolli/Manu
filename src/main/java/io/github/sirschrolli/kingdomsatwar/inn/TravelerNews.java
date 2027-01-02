package io.github.sirschrolli.kingdomsatwar.inn;

import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmLocator;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Was die Reisenden der Herberge erzählen (seit 3.2.6). Richtung und Entfernung stimmen – und gegen Münzen zeichnen sie den Ort mit
 * einem roten X auf eine Karte ({@link TravelerEntity#RUMOR_MAP}).
 * <ul>
 *   <li>der <b>Pilger</b>: wo ein Bauwerk, ein Heiligtum oder ein Dungeon liegt, an dem er auf seiner Wallfahrt vorbeikam;</li>
 *   <li>der <b>Kaufmann</b>: was die Reiche ringsum tun – wer im Krieg liegt (mit dem Spieler), wessen Burg gefallen ist, wo der
 *   Herrscher tot ist, mit wem der Spieler verbündet ist, sonst Stärke und Schwäche eines Reichs; die Karte führt zu seiner Burg;</li>
 *   <li>der <b>Söldner</b>: wo ein gesuchter Hauptmann mit seiner Bande lagert (und was auf seinen Kopf ausgesetzt ist), sonst ein
 *   Räuberlager oder eine Raubritterburg.</li>
 * </ul>
 * Gesucht wird nur in der Oberwelt und nur beim ersten Gespräch (der Reisende merkt es sich).
 */
public final class TravelerNews {
    /** Was er erzählt, wohin die Karte führt (oder {@code null}: keine Karte) und wie der Ort heißt. */
    public record News(Component line, @Nullable BlockPos target, @Nullable Component place) {}

    /** So weit reicht das, wovon ein Reisender gehört hat (Blöcke). */
    static final double REACH = 3000.0;

    /** Die Orte der Pilger: Dungeons, Hallen der Tiefe, Tempel, Klöster, Heiligtümer (Kennungen wie bei {@code /kaw structure}). */
    static final List<String> PILGRIM_SITES = List.of("dungeon", "tiefer_kerker", "spiegel", "labyrinth", "gruft", "zwergenhalle", "trollhoehle",
            "brutgrotte", "schlangentempel", "verschuettetes_kloster", "stille_kathedrale", "pruefungsarena", "sternensturz", "gezeitenschrein",
            "karawanserei", "hexenbaum", "frostgrotte", "versunkener_tempel", "seedrachengebeine", "wasserstollen", "drachenfels");

    private TravelerNews() {}

    /** Was dieser Reisende zu erzählen hat (die Suche läuft hier, einmal je Reisendem). */
    static News find(ServerLevel level, TravelerEntity traveler, ServerPlayer player) {
        ServerLevel overworld = level.getServer().overworld();
        RandomSource random = traveler.getRandom();
        BlockPos from = traveler.blockPosition();
        if (level != overworld) {
            return new News(Component.translatable("traveler.kingdomsatwar.news.far_from_home"), null, null);
        }
        return switch (traveler.kind()) {
            case PILGRIM -> pilgrim(overworld, from, random);
            case MERCHANT -> merchant(overworld, from, player.getUUID(), random);
            case MERCENARY -> mercenary(overworld, from, random);
        };
    }

    // =====================================================================================
    // Der Pilger
    // =====================================================================================

    /** Alle Orte, an denen etwas auf einen wartet (für die Wahrsagerin auf dem Jahrmarkt). */
    public static List<String> sites() {
        return pilgrimSites();
    }

    /** Alle Orte, von denen ein Pilger erzählen kann (dazu die Wunder der Welt). */
    static List<String> pilgrimSites() {
        List<String> ids = new ArrayList<>(PILGRIM_SITES);
        for (var wonder : io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders.all()) {
            if (KawPlaces.level(wonder.kind().world()) == Level.OVERWORLD) {
                ids.add(wonder.place());
            }
        }
        return ids;
    }

    static News pilgrim(ServerLevel overworld, BlockPos from, RandomSource random) {
        List<String> ids = pilgrimSites();
        // drei Orte werden versucht (zufällig gewählt): der erste, den es in der Nähe gibt, ist seine Geschichte
        for (int attempt = 0; attempt < 3 && !ids.isEmpty(); attempt++) {
            KawPlaces.Site site = KawPlaces.site(ids.remove(random.nextInt(ids.size())));
            if (site == null || site.dimension() != Level.OVERWORLD) {
                continue;
            }
            KawPlaces.Spot spot = site.finder().within(overworld, from, REACH);
            if (spot == null) {
                continue;
            }
            return new News(Component.translatable("traveler.kingdomsatwar.news.pilgrim." + (1 + random.nextInt(3)), site.name(),
                    VillageRumors.direction(from, spot.center()), VillageRumors.distance(from, spot.center())), spot.center(), site.name());
        }
        return new News(Component.translatable("traveler.kingdomsatwar.news.pilgrim.none"), null, null);
    }

    // =====================================================================================
    // Der Kaufmann
    // =====================================================================================

    /** Ein Reich und wo seine Burg steht. */
    record Seat(Realm realm, BlockPos pos) {}

    /** Die Reiche ringsum (die großen und die kleineren), die nächsten zuerst. */
    static List<Seat> seats(ServerLevel overworld, BlockPos from) {
        List<Seat> seats = new ArrayList<>();
        RealmState state = RealmState.of(overworld);
        for (Map.Entry<Realm, ChunkPos> great : RealmLocator.all(overworld).entrySet()) {
            BlockPos castle = state.castle(great.getKey());
            seats.add(new Seat(great.getKey(), castle != null ? castle
                    : new BlockPos(great.getValue().getMiddleBlockX(), overworld.getSeaLevel(), great.getValue().getMiddleBlockZ())));
        }
        for (RealmMap.Site site : RealmMap.around(overworld, from, 2)) {
            BlockPos castle = state.castle(site.realm());
            seats.add(new Seat(site.realm(), castle != null ? castle : new BlockPos(site.x(), overworld.getSeaLevel(), site.z())));
        }
        seats.removeIf(seat -> horizontal(from, seat.pos()) > REACH * 1.5);
        seats.sort(Comparator.comparingDouble(seat -> horizontal(from, seat.pos())));
        return seats;
    }

    static News merchant(ServerLevel overworld, BlockPos from, UUID player, RandomSource random) {
        List<Seat> seats = seats(overworld, from);
        if (seats.isEmpty()) {
            return new News(Component.translatable("traveler.kingdomsatwar.news.merchant.none"), null, null);
        }
        // eines der drei nächsten Reiche – wovon man in den Schänken eben spricht
        Seat seat = seats.get(random.nextInt(Math.min(3, seats.size())));
        Realm realm = seat.realm();
        RealmState state = RealmState.of(overworld);
        Component name = realm.displayName();
        Component direction = VillageRumors.direction(from, seat.pos());
        String distance = VillageRumors.distance(from, seat.pos());
        String key;
        Object[] args;
        io.github.sirschrolli.kingdomsatwar.war.fall.Successions.Past past = io.github.sirschrolli.kingdomsatwar.war.fall.Successions.last(overworld, realm);
        io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Mood hold = io.github.sirschrolli.kingdomsatwar.war.fall.Hold.mood(overworld, realm);
        if (state.isConquered(realm)) {
            key = "conquered";
            args = new Object[] {name, direction, distance};
        } else if (past != null && io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.day(overworld.getServer()) - past.day() < 14L) {
            key = "fallen";                                                                    // (so etwas erzählt man sich wochenlang)
            args = new Object[] {past.old().shortName(), state.ruler(realm), realm.shortName(), direction, distance};
        } else if (hold == io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Mood.TORN) {
            key = "torn";
            args = new Object[] {realm.shortName(), direction, distance};
        } else if (hold == io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Mood.BRITTLE || hold == io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Mood.RESTLESS && random.nextBoolean()) {
            key = "restless";
            args = new Object[] {realm.shortName(), direction, distance, io.github.sirschrolli.kingdomsatwar.war.fall.Hold.reason(io.github.sirschrolli.kingdomsatwar.war.fall.Hold.trouble(overworld, realm).ordinal())};
        } else if (state.atWar(realm, player)) {
            key = "war";
            args = new Object[] {name, direction, distance};
        } else if (state.isLordFallen(realm)) {
            key = "lord_fallen";
            args = new Object[] {name, direction, distance};
        } else {
            RealmState.Pact pact = state.pactIfPresent(realm, player);
            if (pact != null && pact.tributary()) {
                key = "tribute";
                args = new Object[] {name, direction, distance};
            } else if (pact != null && pact.treaty() == RealmState.Treaty.ALLIANCE) {
                key = "alliance";
                args = new Object[] {name, direction, distance};
            } else if (pact != null && pact.treaty() == RealmState.Treaty.TRADE) {
                key = "trade";
                args = new Object[] {name, direction, distance};
            } else {
                key = random.nextBoolean() ? "traits" : "ruler";
                args = key.equals("traits") ? new Object[] {name, direction, distance, realm.strength().displayName(), realm.weakness().displayName()}
                        : new Object[] {state.ruler(realm), name, direction, distance, realm.strength().displayName()};
            }
        }
        return new News(Component.translatable("traveler.kingdomsatwar.news.merchant." + key, args), seat.pos(), name);
    }

    // =====================================================================================
    // Der Söldner
    // =====================================================================================

    static News mercenary(ServerLevel overworld, BlockPos from, RandomSource random) {
        Gang wanted = null;
        double best = Double.MAX_VALUE;
        for (Gang gang : Gangs.of(overworld.getServer()).near(from, (int) REACH)) {
            if (gang.state() != Gang.WAITING && gang.state() != Gang.CAMPED) {
                continue;
            }
            double d = horizontal(from, gang.camp());
            if (d < best) {
                best = d;
                wanted = gang;
            }
        }
        if (wanted != null) {
            Component place = Component.translatable("traveler.kingdomsatwar.place.gang", wanted.name());
            return new News(Component.translatable("traveler.kingdomsatwar.news.mercenary.wanted", wanted.name(), Coins.format(wanted.reward()),
                    VillageRumors.direction(from, wanted.camp()), VillageRumors.distance(from, wanted.camp())), wanted.camp(), place);
        }
        for (String id : List.of("raeuberlager", "raubritterburg")) {
            KawPlaces.Site site = KawPlaces.site(id);
            KawPlaces.Spot spot = site == null ? null : site.finder().within(overworld, from, REACH);
            if (spot != null) {
                return new News(Component.translatable("traveler.kingdomsatwar.news.mercenary." + id, VillageRumors.direction(from, spot.center()),
                        VillageRumors.distance(from, spot.center())), spot.center(), site.name());
            }
        }
        return new News(Component.translatable("traveler.kingdomsatwar.news.mercenary.none"), null, null);
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }
}
