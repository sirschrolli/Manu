package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Sagt, womit das Spiel seine Zeit verbringt (nur für die Vorführungen): Alle paar Millisekunden wird nachgesehen, woran das Bild und der Server
 * gerade arbeiten; am Ende steht im Protokoll, welcher Anteil auf welche Methode fällt.
 */
final class Sampler {
    private static final int EVERY = 4;

    private volatile boolean runs = true;
    private final String title;
    private final Thread[] watched;

    private Sampler(String title, Thread... watched) {
        this.title = title;
        this.watched = watched;
    }

    static Sampler start(String title, Thread... watched) {
        Sampler sampler = new Sampler(title, watched);
        Thread thread = new Thread(sampler::run, "Stichproben");
        thread.setDaemon(true);
        thread.start();
        return sampler;
    }

    void stop() {
        this.runs = false;
    }

    private record Tally(Map<String, Integer> within, Map<String, Integer> top, int[] count) {}

    private void run() {
        Tally[] tallies = new Tally[this.watched.length];
        for (int i = 0; i < tallies.length; i++) {
            tallies[i] = new Tally(new HashMap<>(), new HashMap<>(), new int[1]);
        }
        while (this.runs) {
            for (int i = 0; i < tallies.length; i++) {
                StackTraceElement[] stack = this.watched[i].getStackTrace();
                if (stack.length == 0) {
                    continue;
                }
                Tally tally = tallies[i];
                tally.count[0]++;
                tally.top.merge(name(stack[0]), 1, Integer::sum);
                Set<String> seen = new HashSet<>();
                for (StackTraceElement at : stack) {
                    String name = name(at);
                    if (seen.add(name)) {
                        tally.within.merge(name, 1, Integer::sum);
                    }
                }
            }
            try {
                Thread.sleep(EVERY);
            } catch (InterruptedException stopped) {
                return;
            }
        }
        for (int i = 0; i < tallies.length; i++) {
            Tally tally = tallies[i];
            StringBuilder out = new StringBuilder();
            out.append("[Showcase] Stichproben ").append(this.title).append(" / ").append(this.watched[i].getName()).append(": ").append(tally.count[0]).append(" Proben");
            KingdomsAtWar.LOGGER.info(out.toString());
            write("darin", tally.within, tally.count[0], 110);
            write("selbst", tally.top, tally.count[0], 40);
        }
    }

    private static void write(String what, Map<String, Integer> counts, int all, int most) {
        // (wenige lange Zeilen: Das Protokoll der Vorführungen wird nach einer Anzahl Zeilen abgeschnitten)
        KingdomsAtWar.LOGGER.info("[Showcase] {} {}", what, counts.entrySet().stream().sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).limit(most)
                .map(e -> String.format(java.util.Locale.ROOT, "%.1f %s", 100.0 * e.getValue() / Math.max(1, all), e.getKey())).collect(java.util.stream.Collectors.joining(" | ")));
    }

    private static String name(StackTraceElement at) {
        String type = at.getClassName();
        return type.substring(type.lastIndexOf('.') + 1) + "." + at.getMethodName();
    }
}
