package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import java.util.Map;

/**
 * Wie lange die Bewegungen der Spinnen dauern (Ticks) und wann darin etwas geschieht, für den Server. Die Bewegungen selbst stehen in
 * {@code assets/kingdomsatwar/beast/spinne_<art>.beast}.
 *
 * <p>ERZEUGT von tools/wesen/ausgeben.py – nicht von Hand ändern.
 */
public final class SpiderClips {
    /** Dauer und Marken einer Bewegung. */
    public record Time(int ticks, Map<String, Integer> marks) {
        /** Wann (Tick) das geschieht. */
        public int at(String mark) {
            return this.marks.getOrDefault(mark, this.ticks);
        }
    }

    private static final Time NONE = new Time(20, Map.of());

    private static final Map<String, Time> ALL = Map.ofEntries(
            Map.entry("wald/angriff", new Time(34, Map.of("los", 16))),
            Map.entry("wueste/angriff", new Time(20, Map.of("weg", 15))),
            Map.entry("wueste/tarnen", new Time(34, Map.of())),
            Map.entry("wueste/getarnt", new Time(130, Map.of())),
            Map.entry("wueste/hervor", new Time(20, Map.of("treffer", 4))),
            Map.entry("dschungel/angriff", new Time(12, Map.of("los", 12))),
            Map.entry("schnee/angriff", new Time(28, Map.of("treffer", 14))),
            Map.entry("sumpf/angriff", new Time(13, Map.of("los", 13))),
            Map.entry("sumpf/stoss", new Time(10, Map.of())),
            Map.entry("sumpf/halten", new Time(20, Map.of())),
            Map.entry("wiese/angriff", new Time(30, Map.of("treffer", 17))),
            Map.entry("bluete/getarnt", new Time(160, Map.of())),
            Map.entry("bluete/angriff", new Time(24, Map.of("treffer", 9))),
            Map.entry("bluete/halten", new Time(20, Map.of())),
            Map.entry("dunkel/angriff", new Time(58, Map.ofEntries(Map.entry("stich1", 12), Map.entry("x1", 9), Map.entry("z1", 34), Map.entry("stich2", 20), Map.entry("x2", -10), Map.entry("z2", 36), Map.entry("stich3", 28), Map.entry("x3", 21), Map.entry("z3", 27), Map.entry("stich4", 36), Map.entry("x4", -22), Map.entry("z4", 28), Map.entry("stich5", 45), Map.entry("x5", -3), Map.entry("z5", 38)))),
            Map.entry("hoehle/angriff", new Time(22, Map.of("treffer", 10))),
            Map.entry("witwe/angriff", new Time(34, Map.of("treffer", 14))),
            Map.entry("tiefe/angriff", new Time(40, Map.of("eins", 13, "zwei", 25))));

    private SpiderClips() {}

    /** Die Bewegung {@code clip} der Art {@code kind} („wald“, „witwe“ …). */
    public static Time of(String kind, String clip) {
        return ALL.getOrDefault(kind + "/" + clip, NONE);
    }
}
