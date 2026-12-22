package io.github.sirschrolli.kingdomsatwar.advancement;

import java.util.List;
import java.util.function.ToLongFunction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;

/**
 * Eine Zahl, die über einen Spieler etwas aussagt (Blöcke gelaufen, Bewohner der Siedlung, Arten im Fischbuch …). Der {@link Collector}
 * liest sie alle paar Sekunden ab. Zwei Zähler mit derselben Kennung sind derselbe – so wird jede Zahl nur einmal ermittelt.
 */
public final class Meter {
    private final String id;
    private final ToLongFunction<ServerPlayer> gauge;

    public Meter(String id, ToLongFunction<ServerPlayer> gauge) {
        this.id = id;
        this.gauge = gauge;
    }

    public String id() {
        return this.id;
    }

    public long read(ServerPlayer player) {
        return this.gauge.applyAsLong(player);
    }

    /** Eine Zahl aus der Statistik von Minecraft. */
    public static Meter stat(Identifier stat) {
        return new Meter("stat/" + stat.getPath(), player -> player.getStats().getValue(Stats.CUSTOM.get(stat)));
    }

    /** Mehrere Zahlen aus der Statistik von Minecraft zusammen. */
    public static Meter stats(String id, Identifier... stats) {
        return new Meter("stats/" + id, player -> {
            long sum = 0;
            for (Identifier stat : stats) {
                sum += player.getStats().getValue(Stats.CUSTOM.get(stat));
            }
            return sum;
        });
    }

    /** Wege aus der Statistik von Minecraft, in Blöcken (dort stehen Zentimeter). */
    public static Meter blocks(String id, Identifier... stats) {
        return new Meter("blocks/" + id, player -> {
            long sum = 0;
            for (Identifier stat : stats) {
                sum += player.getStats().getValue(Stats.CUSTOM.get(stat));
            }
            return sum / 100L;
        });
    }

    /** Wie oft das Spiel {@link Achievements#grant} (oder {@link Tally#add}) für {@code key} gerufen hat. */
    public static Meter tally(String key) {
        return new Meter("tally/" + key, player -> Tally.of(player, key));
    }

    static <T> long sum(ServerPlayer player, StatType<T> type, List<T> things) {
        ServerStatsCounter stats = player.getStats();
        long sum = 0;
        for (T thing : things) {
            sum += stats.getValue(type.get(thing));
        }
        return sum;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Meter meter && meter.id.equals(this.id);
    }

    @Override
    public int hashCode() {
        return this.id.hashCode();
    }

    @Override
    public String toString() {
        return this.id;
    }
}
