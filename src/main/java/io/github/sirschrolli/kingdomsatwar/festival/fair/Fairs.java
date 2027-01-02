package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import org.jspecify.annotations.Nullable;

/** Die Feste und Märkte, die gerade laufen (seit 2.0): zu jedem Festplatz Tanz, Spiele und Gaukler ({@link Fair}), zu jedem Marktplatz Buden und Händler ({@link Market}). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Fairs {
    private static final Map<UUID, Gathering> FAIRS = new HashMap<>();

    private Fairs() {}

    /** Auf dem Prüfserver bleiben die Festplätze der anderen Prüfungen leer. */
    public static boolean testing;

    /** Jeden Tick, solange der Festplatz da ist (aus {@link FestivalEntity}). */
    public static void tick(ServerLevel level, FestivalEntity square) {
        if (!testing && level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) {
            return;
        }
        Gathering fair = FAIRS.get(square.getUUID());
        if (fair != null && fair.square != square) {
            fair.over(level);                                                                  // (das Dorf war inzwischen nicht geladen)
            fair = null;
        }
        if (fair == null) {
            fair = square instanceof MarketEntity ? new Market(square) : new Fair(square);
            FAIRS.put(square.getUUID(), fair);
        }
        fair.tick(level);
    }

    /** Ist ein Festplatz fort (das Fest ist vorbei, oder niemand ist mehr in der Nähe), gehen auch alle, die zu ihm gehören. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!FAIRS.isEmpty() && event.getLevel() instanceof ServerLevel level) {
            FAIRS.values().removeIf(fair -> {
                if (fair.square.level() != level || !fair.square.isRemoved()) {
                    return false;
                }
                fair.over(level);
                return true;
            });
        }
    }

    static boolean knows(Entity entity) {
        return of(entity) != null;
    }

    private static @Nullable Gathering of(Entity entity) {
        for (Gathering fair : FAIRS.values()) {
            if (fair.has(entity)) {
                return fair;
            }
        }
        return null;
    }

    static boolean talk(ServerPlayer player, RevellerEntity who) {
        Gathering fair = of(who);
        return fair != null && !player.isSpectator() && fair.talk(player.level(), player, who);
    }

    static void click(ServerPlayer player, FairPropEntity prop) {
        Gathering fair = of(prop);
        if (fair != null && !player.isSpectator()) {
            fair.click(player.level(), player, prop);
        }
    }

    static void hit(ServerPlayer player, FairPropEntity prop) {
        Gathering fair = of(prop);
        if (fair != null && !player.isSpectator()) {
            fair.hit(player.level(), player, prop);
        }
    }

    /** Der nächste Jahrmarkt im Umkreis ({@code null}: keiner). */
    static @Nullable Market market(ServerLevel level, Vec3 near, double reach) {
        Market best = null;
        double far = reach * reach;
        for (Gathering gathering : FAIRS.values()) {
            if (gathering instanceof Market market && market.square.level() == level && !market.square.isRemoved() && market.square.distanceToSqr(near) < far) {
                best = market;
                far = market.square.distanceToSqr(near);
            }
        }
        return best;
    }

    private static @Nullable Horseshoes match(UUID player) {
        for (Gathering gathering : FAIRS.values()) {
            if (gathering instanceof Fair fair) {
                for (Game game : fair.games) {
                    if (game instanceof Horseshoes match && match.plays(player)) {
                        return match;
                    }
                }
            }
        }
        return null;
    }

    /** Wirft er gerade um Punkte? */
    static boolean throwing(UUID player) {
        return match(player) != null;
    }

    /** Ein geliehenes Hufeisen verlässt die Hand; {@code false}: nicht von hier aus. */
    static boolean thrown(ServerPlayer player) {
        Horseshoes match = match(player.getUUID());
        return match != null && match.thrown(player);
    }

    /** Der Pflock, auf den er wirft ({@code null}: keiner). */
    static @Nullable Vec3 stake(UUID player) {
        Horseshoes match = match(player);
        return match == null ? null : match.stake;
    }

    static void landed(ServerLevel level, UUID player, Vec3 at) {
        Horseshoes match = match(player);
        if (match != null) {
            match.landed(level, player, at);
        }
    }

    /** Wer geht oder stirbt, nimmt nichts davon mit. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.setData(Fairground.REVEL, Revel.NONE);
            HorseshoeItem.takeBack(player);
        }
    }

    // =====================================================================================
    // Für Prüfungen und Vorführungen
    // =====================================================================================

    public static @Nullable Fair at(ServerLevel level, Vec3 near) {
        return FAIRS.values().stream().filter(fair -> fair instanceof Fair && fair.square.level() == level).map(Fair.class::cast)
                .min(java.util.Comparator.comparingDouble(fair -> fair.square.distanceToSqr(near))).orElse(null);
    }

    public static List<String> games(Fair fair) {
        return fair.games.stream().map(game -> game.prop.kind().id()).toList();
    }

    public static @Nullable FairPropEntity prop(Fair fair, FairProp kind) {
        return fair.games.stream().map(game -> game.prop).filter(prop -> prop.kind() == kind).findFirst().orElse(null);
    }

    public static @Nullable Vec3 floor(Fair fair) {
        return fair.ring == null ? null : fair.ring.center;
    }

    public static String phase(Fair fair) {
        return fair.ring == null ? "-" : fair.ring.phase.name();
    }

    /** Der Tanz beginnt sofort (bei diesem Schlag); wer mitmachen soll, wird eingereiht. */
    public static void dance(ServerLevel level, Fair fair, double beat, ServerPlayer... players) {
        if (fair.ring != null) {
            fair.ring.force(level, beat, players);
        }
    }

    public static List<RevellerEntity> dancers(Fair fair) {
        return fair.ring == null ? List.of() : List.copyOf(fair.ring.dancers);
    }

    public static List<RevellerEntity> minstrels(Fair fair) {
        return fair.ring == null ? List.of() : List.copyOf(fair.ring.minstrels);
    }

    public static List<RevellerEntity> artists(Fair fair) {
        return List.copyOf(fair.artists);
    }

    public static void play(ServerPlayer player, Fair fair, FairProp kind) {
        FairPropEntity prop = prop(fair, kind);
        if (prop != null) {
            click(player, prop);
        }
    }

    /** Ein Schlag auf den Lukas, der genau so hoch geht. */
    public static void strike(ServerLevel level, Fair fair, @Nullable ServerPlayer player, float height) {
        for (Game game : fair.games) {
            if (game instanceof Striker striker) {
                striker.strike(level, player, height);
            }
        }
    }

    /** Ein Hufeisen landet so gut, wie man will (Punkte). */
    public static void land(ServerLevel level, ServerPlayer player, int points) {
        Horseshoes match = match(player.getUUID());
        if (match != null) {
            match.landed(level, player.getUUID(), match.stake.add(points == 3 ? 0.0 : points == 2 ? 1.0 : points == 1 ? 2.0 : 4.0, 0.0, 0.0));
        }
    }

    public static String state(Fair fair, FairProp kind) {
        for (Game game : fair.games) {
            if (game.prop.kind() == kind) {
                return game instanceof SackRace race ? race.phase + " " + race.ways() : game instanceof PieContest pies ? pies.phase.toString() : "";
            }
        }
        return "-";
    }
}
