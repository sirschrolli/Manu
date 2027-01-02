package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import java.util.Map;

/**
 * Wie lange die Bewegungen der drei Gestalten Iridias dauern (Ticks) und wann darin etwas geschieht, für den Server. Die Bewegungen selbst stehen in
 * {@code assets/kingdomsatwar/beast/iridia_<art>.beast}.
 *
 * <p>ERZEUGT von tools/wesen/ausgeben.py – nicht von Hand ändern.
 */
public final class IridiaClips {
    /** Dauer und Marken einer Bewegung. */
    public record Time(int ticks, Map<String, Integer> marks) {
        /** Wann (Tick) das geschieht. */
        public int at(String mark) {
            return this.marks.getOrDefault(mark, this.ticks);
        }
    }

    private static final Time NONE = new Time(20, Map.of());

    private static final Map<String, Time> ALL = Map.ofEntries(
            Map.entry("raupe/ruhe", new Time(160, Map.of())),
            Map.entry("raupe/gang", new Time(24, Map.of())),
            Map.entry("raupe/drohen", new Time(56, Map.of())),
            Map.entry("raupe/biss", new Time(32, Map.of("treffer", 19))),
            Map.entry("raupe/spucken", new Time(48, Map.of("eins", 17, "zwei", 25, "drei", 33))),
            Map.entry("raupe/borsten", new Time(34, Map.of("los", 22))),
            Map.entry("raupe/einrollen", new Time(18, Map.of())),
            Map.entry("raupe/rollen", new Time(24, Map.of())),
            Map.entry("raupe/ausrollen", new Time(16, Map.of())),
            Map.entry("raupe/benommen", new Time(50, Map.of())),
            Map.entry("raupe/treffer", new Time(10, Map.of())),
            Map.entry("raupe/verpuppen", new Time(100, Map.of())),
            Map.entry("puppe/ruhe", new Time(120, Map.of())),
            Map.entry("puppe/treffer", new Time(18, Map.of())),
            Map.entry("puppe/reissen", new Time(60, Map.of())),
            Map.entry("falter/ruhe", new Time(220, Map.of())),
            Map.entry("falter/sitzen", new Time(240, Map.of())),
            Map.entry("falter/steckt", new Time(40, Map.of())),
            Map.entry("falter/gleiten", new Time(160, Map.of())),
            Map.entry("falter/augen", new Time(86, Map.of("offen", 30, "zu", 74))),
            Map.entry("falter/sturm", new Time(78, Map.of("los", 26, "ende", 72))),
            Map.entry("falter/spinnen", new Time(52, Map.of("eins", 17, "zwei", 24, "drei", 31))),
            Map.entry("falter/schwarm", new Time(62, Map.of("los", 14, "ende", 50))),
            Map.entry("falter/sturz", new Time(40, Map.of())),
            Map.entry("falter/krallen", new Time(26, Map.of("links", 9, "rechts", 15))),
            Map.entry("falter/treffer", new Time(12, Map.of())),
            Map.entry("falter/schlupf", new Time(90, Map.of("auf", 72))),
            Map.entry("falter/tod", new Time(110, Map.of())));

    private IridiaClips() {}

    /** Die Bewegung {@code clip} der Art {@code kind} („raupe“, „puppe“, „falter“). */
    public static Time of(String kind, String clip) {
        return ALL.getOrDefault(kind + "/" + clip, NONE);
    }
}
