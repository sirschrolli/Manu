package io.github.sirschrolli.kingdomsatwar.war;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Wann ein Reisender erfährt, wessen Land er betritt (seit 1.1): erst, wenn er auch bleibt. Wer über die Grafschaften hinwegfliegt oder an einer Grenze hin und her geht, bekam sonst bei
 * jedem Wechsel das Banner. Groß stellt sich ein Reich vor, wenn er das erste Mal darin verweilt, nie zwei in derselben Minute; eine Zeile über der Leiste nennt den Wechsel in ein bekanntes,
 * denselben höchstens alle drei Minuten. Karte und Wachen wissen es weiter sofort.
 */
public final class RealmTidings {
    /** Was jetzt zu sagen ist. */
    public enum News {
        NONE, BIG, LINE
    }

    /** So lange (Ticks) muss er dort sein. */
    public static final int STAY = 80;
    /** Wer schneller ist (Blöcke je Tick), reist nur durch: acht Blöcke je Sekunde. */
    private static final double BRISK = 0.4;
    /** Zwei große Titel liegen mindestens so weit auseinander, zwei gleiche Zeilen so weit (Ticks). */
    private static final int GAP = 1200;
    private static final int AGAIN = 3600;

    private String id;
    private long since;
    private boolean placed;
    private double x;
    private double z;
    private long at;
    private String told;
    private long big = -GAP;
    private boolean quiet;
    private final Map<String, Long> lines = new HashMap<>();
    /** Reiche, die sich ihm noch vorstellen. */
    private final Set<String> fresh = new HashSet<>();

    /** In wessen Land er zuletzt stand ({@code null}: Er ist eben erst in die Welt gekommen). */
    public String id() {
        return this.id;
    }

    /** Er steht jetzt hier; {@code isNew}: Dieses Reich betritt er zum ersten Mal. */
    public News look(String here, double newX, double newZ, long now, boolean isNew) {
        boolean brisk = this.placed && Math.hypot(newX - this.x, newZ - this.z) > BRISK * Math.max(1L, now - this.at);
        this.x = newX;
        this.z = newZ;
        this.at = now;
        this.placed = true;
        if (!here.equals(this.id)) {
            this.quiet = this.id == null; // über bekanntes Land kein Wort, wenn er eben erst kommt
            this.id = here;
            this.since = now;
            if (isNew) {
                this.fresh.add(here);
            }
        }
        if (here.equals(this.told) || brisk || now - this.since < STAY) {
            return News.NONE;
        }
        this.told = here;
        if (this.fresh.contains(here) && now - this.big >= GAP) {
            this.fresh.remove(here);
            this.big = now;
            return News.BIG;
        }
        Long last = this.lines.get(here);
        if (this.quiet || last != null && now - last < AGAIN) {
            return News.NONE;
        }
        this.lines.put(here, now);
        return News.LINE;
    }
}
