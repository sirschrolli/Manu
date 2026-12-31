package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

/** Was die großen Spinnen ihrem Zeichner verraten (seit 2.0): schlafend oder wach, welche Kunst gerade läuft, wann sie zuletzt zuschlugen. */
public interface SpiderBoss {
    boolean isAwake();

    /** Welche Kunst gerade läuft: 1, 2, … (in der Reihenfolge ihrer Künste) oder 0 für keine. */
    int special();

    /** Wie lange (Ticks) sie schon läuft (auf dem Client). */
    float specialTicks(float partialTick);

    /** Wie lange (Ticks) der letzte gewöhnliche Hieb her ist (auf dem Client; kleiner 0: keiner). */
    float swingTicks(float partialTick);
}
