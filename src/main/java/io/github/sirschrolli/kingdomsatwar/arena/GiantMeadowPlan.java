package io.github.sirschrolli.kingdomsatwar.arena;

import java.util.List;

/**
 * Was auf der Riesenwiese steht und liegt (von der Mitte des Platzes aus, in Blöcken): Dahinter ist man vor dem Flügelsturm sicher, und daran rollt sich die Raupe den Kopf wund.
 *
 * <p>ERZEUGT von tools/schoepfung/riesenwiese.py – nicht von Hand ändern.
 */
public final class GiantMeadowPlan {
    public enum Kind {
        /** Ein Ritterhelm, eine Goldmünze, ein Ring, eine Eichel, ein Kiesel: hart, groß und im Weg. */
        HELMET, COIN, RING, ACORN, PEBBLE,
        /** Kleeblatt auf seinem Stängel, ein Büschel Gras: Sie geben nach. */
        CLOVER, GRASS,
        /** Ein Tautropfen: Wer hineinläuft, wird erfrischt. */
        DEW;

        /** Hält es eine rollende Riesenraupe auf? */
        public boolean hard() {
            return this.ordinal() <= PEBBLE.ordinal();
        }
    }

    /** Ein Ding: wo es steht, wie weit (Halbmesser) und wie hoch es ist. */
    public record Thing(Kind kind, double x, double z, double radius, double height) {}

    /** Hier oben (von der Mitte aus) hängt der Seidenfaden der Puppe an der Glockenblume. */
    public static final double HOOK_X = 0.0;
    public static final double HOOK_Y = 46.0;
    public static final double HOOK_Z = -16.0;

    public static final List<Thing> THINGS = List.of(
            new Thing(Kind.GRASS, 43.7, 10.9, 2.4, 14.4),
            new Thing(Kind.GRASS, 28.3, 36.2, 2.4, 13.2),
            new Thing(Kind.GRASS, -16.5, 40.8, 2.4, 15.6),
            new Thing(Kind.GRASS, -23.0, 19.3, 2.4, 10.2),
            new Thing(Kind.GRASS, -45.3, -8.0, 2.4, 15.6),
            new Thing(Kind.GRASS, -28.8, -27.8, 2.4, 12.0),
            new Thing(Kind.GRASS, -17.6, -43.6, 2.4, 13.2),
            new Thing(Kind.GRASS, 23.6, -18.5, 2.4, 10.2),
            new Thing(Kind.GRASS, 46.0, -9.8, 2.4, 16.2),
            new Thing(Kind.CLOVER, 34.8, 21.7, 1.4, 9.0),
            new Thing(Kind.CLOVER, 25.3, 21.2, 1.4, 5.0),
            new Thing(Kind.CLOVER, -38.9, 15.7, 1.4, 11.0),
            new Thing(Kind.CLOVER, -28.6, 16.5, 1.4, 6.0),
            new Thing(Kind.CLOVER, -35.6, -24.0, 1.4, 8.0),
            new Thing(Kind.CLOVER, 23.3, 37.3, 1.4, 7.0),
            new Thing(Kind.CLOVER, 36.4, -21.0, 1.4, 10.0),
            new Thing(Kind.CLOVER, -5.6, -39.6, 1.4, 7.0),
            new Thing(Kind.PEBBLE, -11.0, 19.1, 3.2, 1.5),
            new Thing(Kind.PEBBLE, -14.8, -18.9, 3.8, 1.8),
            new Thing(Kind.PEBBLE, 5.9, -33.5, 3.4, 1.6),
            new Thing(Kind.PEBBLE, -36.9, -3.2, 4.8, 2.3),
            new Thing(Kind.ACORN, -26.0, -7.4, 5.2, 9.0),
            new Thing(Kind.HELMET, 38.0, 1.3, 10.5, 15.0),
            new Thing(Kind.COIN, -40.5, -4.6, 3.0, 16.0),
            new Thing(Kind.COIN, -39.4, 0.3, 3.0, 16.0),
            new Thing(Kind.COIN, -38.4, 5.2, 3.0, 16.0),
            new Thing(Kind.COIN, -37.3, 10.1, 3.0, 16.0),
            new Thing(Kind.RING, 29.8, -24.3, 2.2, 12.0),
            new Thing(Kind.RING, 14.6, -32.4, 2.2, 12.0),
            new Thing(Kind.DEW, 18.0, 31.2, 5.0, 9.0),
            new Thing(Kind.DEW, -28.5, 29.5, 6.5, 11.7),
            new Thing(Kind.DEW, -28.3, -12.6, 4.2, 7.6),
            new Thing(Kind.DEW, 44.2, 16.1, 7.0, 12.6),
            new Thing(Kind.DEW, -13.4, -30.1, 5.2, 9.4),
            new Thing(Kind.DEW, -8.2, 46.3, 5.5, 9.9));

    private GiantMeadowPlan() {}
}
