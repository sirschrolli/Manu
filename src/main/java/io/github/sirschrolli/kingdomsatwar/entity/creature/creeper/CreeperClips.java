package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import java.util.Map;

/**
 * Wie lange die Bewegungen der Kriecher dauern (Ticks) und wann darin etwas geschieht, für den Server. Die Bewegungen selbst stehen in
 * {@code assets/kingdomsatwar/beast/creeper_<art>.beast}.
 *
 * <p>ERZEUGT von tools/wesen/ausgeben.py – nicht von Hand ändern.
 */
public final class CreeperClips {
    /** Dauer und Marken einer Bewegung. */
    public record Time(int ticks, Map<String, Integer> marks) {
        /** Wann (Tick) das geschieht. */
        public int at(String mark) {
            return this.marks.getOrDefault(mark, this.ticks);
        }
    }

    private static final Time NONE = new Time(20, Map.of());

    private static final Map<String, Time> ALL = Map.ofEntries(
            Map.entry("wald/tarn", new Time(160, Map.of())),
            Map.entry("wald/auf", new Time(15, Map.of("da", 6))),
            Map.entry("wald/ab", new Time(18, Map.of())),
            Map.entry("wald/angriff", new Time(38, Map.of("treffer", 14))),
            Map.entry("wald/tod", new Time(30, Map.of())),
            Map.entry("wueste/tarn", new Time(160, Map.of())),
            Map.entry("wueste/auf", new Time(15, Map.of("da", 6))),
            Map.entry("wueste/ab", new Time(18, Map.of())),
            Map.entry("wueste/angriff", new Time(30, Map.of("treffer", 12))),
            Map.entry("wueste/tod", new Time(30, Map.of())),
            Map.entry("schnee/sturm", new Time(20, Map.of())),
            Map.entry("schnee/tarn", new Time(160, Map.of())),
            Map.entry("schnee/auf", new Time(15, Map.of("da", 6))),
            Map.entry("schnee/ab", new Time(18, Map.of())),
            Map.entry("schnee/angriff", new Time(24, Map.of("los", 22))),
            Map.entry("schnee/stoss", new Time(18, Map.of("treffer", 5))),
            Map.entry("schnee/tod", new Time(30, Map.of())),
            Map.entry("hoehle/tarn", new Time(160, Map.of())),
            Map.entry("hoehle/auf", new Time(16, Map.of("da", 6))),
            Map.entry("hoehle/ab", new Time(19, Map.of())),
            Map.entry("hoehle/angriff", new Time(38, Map.of("treffer", 16, "nochmal", 25))),
            Map.entry("hoehle/tod", new Time(30, Map.of())),
            Map.entry("dschungel/tarn", new Time(160, Map.of())),
            Map.entry("dschungel/auf", new Time(16, Map.of("da", 6))),
            Map.entry("dschungel/ab", new Time(19, Map.of())),
            Map.entry("dschungel/angriff", new Time(38, Map.of("pfluecken", 8, "treffer", 21))),
            Map.entry("dschungel/tod", new Time(30, Map.of())),
            Map.entry("sumpf/tarn", new Time(160, Map.of())),
            Map.entry("sumpf/auf", new Time(14, Map.of("da", 6))),
            Map.entry("sumpf/ab", new Time(17, Map.of())),
            Map.entry("sumpf/angriff", new Time(46, Map.of("treffer", 17, "ende", 32))),
            Map.entry("sumpf/tod", new Time(30, Map.of())),
            Map.entry("kueste/tarn", new Time(160, Map.of())),
            Map.entry("kueste/auf", new Time(14, Map.of("da", 6))),
            Map.entry("kueste/ab", new Time(17, Map.of())),
            Map.entry("kueste/angriff", new Time(40, Map.of("treffer", 13, "zug", 18))),
            Map.entry("kueste/tod", new Time(30, Map.of())),
            Map.entry("berg/tarn", new Time(160, Map.of())),
            Map.entry("berg/auf", new Time(16, Map.of("da", 6))),
            Map.entry("berg/ab", new Time(19, Map.of())),
            Map.entry("berg/angriff", new Time(12, Map.of("los", 11))),
            Map.entry("berg/rollen", new Time(10, Map.of())),
            Map.entry("berg/ausrollen", new Time(16, Map.of())),
            Map.entry("berg/tod", new Time(30, Map.of())),
            Map.entry("tiefe/tarn", new Time(160, Map.of())),
            Map.entry("tiefe/auf", new Time(16, Map.of("da", 6))),
            Map.entry("tiefe/ab", new Time(19, Map.of())),
            Map.entry("tiefe/angriff", new Time(38, Map.of("treffer", 14))),
            Map.entry("tiefe/tod", new Time(30, Map.of())),
            Map.entry("glut/sturm", new Time(20, Map.of())),
            Map.entry("glut/tarn", new Time(160, Map.of())),
            Map.entry("glut/auf", new Time(14, Map.of("da", 6))),
            Map.entry("glut/ab", new Time(17, Map.of())),
            Map.entry("glut/angriff", new Time(22, Map.of("los", 18))),
            Map.entry("glut/tod", new Time(30, Map.of())),
            Map.entry("leere/tarn", new Time(160, Map.of())),
            Map.entry("leere/auf", new Time(16, Map.of("da", 6))),
            Map.entry("leere/ab", new Time(18, Map.of())),
            Map.entry("leere/angriff", new Time(56, Map.of("treffer", 13, "schluss", 47))),
            Map.entry("leere/weg", new Time(6, Map.of())),
            Map.entry("leere/da", new Time(10, Map.of())),
            Map.entry("leere/tod", new Time(30, Map.of())),
            Map.entry("riese/tarn", new Time(160, Map.of())),
            Map.entry("riese/auf", new Time(62, Map.of("da", 24))),
            Map.entry("riese/angriff", new Time(44, Map.of("treffer", 21))),
            Map.entry("riese/wurzeln", new Time(54, Map.of("treffer", 22))),
            Map.entry("riese/samen", new Time(48, Map.of("los", 10, "ende", 34))),
            Map.entry("riese/bruellen", new Time(62, Map.of("los", 20))),
            Map.entry("riese/tod", new Time(80, Map.of())));

    private CreeperClips() {}

    /** Die Bewegung {@code clip} der Art {@code kind} („wald“, „riese“ …). */
    public static Time of(String kind, String clip) {
        return ALL.getOrDefault(kind + "/" + clip, NONE);
    }
}
