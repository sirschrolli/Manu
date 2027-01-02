package io.github.sirschrolli.kingdomsatwar.festival.fair;

/**
 * Was auf einem Festplatz aufgebaut wird (seit 2.0): Breite und Tiefe des Platzes (die Vorderseite schaut zur Mitte des Dorfs) und der Kasten, den man anklicken kann (Breite, Höhe, Tiefe).
 */
public enum FairProp {
    /** Hau den Lukas: Ein Licht läuft die Leiter hinauf und hinunter; wer zuschlägt, wenn es oben ist, lässt die Glocke klingen. */
    STRIKER("striker", 3, 4, 1.3f, 5.6f, 1.3f),
    /** Sackhüpfen: vier Bahnen von der Startlinie zum Ziel. */
    SACKS("sacks", 7, 17, 1.6f, 1.2f, 1.0f),
    /** Hufeisenwerfen: drei Würfe auf einen Pflock. */
    HORSESHOES("horseshoes", 3, 10, 1.2f, 1.3f, 0.9f),
    /** Wettessen an der Festtafel. */
    PIES("pies", 7, 5, 4.6f, 1.25f, 1.2f),
    /** Kein Spiel: das Podest, auf dem die Spielleute stehen. */
    PODIUM("podium", 4, 3, 3.7f, 0.44f, 1.8f),
    /** Die Buden auf dem Jahrmarkt: hinter der Theke steht, wer verkauft; anklicken kann man die ganze Bude. */
    SWEETS("sweets", 4, 5, 2.7f, 2.9f, 1.85f),
    SPICES("spices", 4, 5, 2.7f, 2.9f, 1.85f),
    ARMS("arms", 4, 5, 2.7f, 2.9f, 1.85f),
    ANIMALS("animals", 4, 5, 2.7f, 2.9f, 1.85f),
    CLOTH("cloth", 4, 5, 2.7f, 2.9f, 1.85f),
    MAPS("maps", 4, 5, 2.7f, 2.9f, 1.85f),
    /** Das Zelt der Wahrsagerin. */
    FORTUNE("fortune", 4, 6, 2.6f, 4.0f, 2.6f),
    /** Das Puppentheater: Gespielt wird seit {@link FairPropEntity#since()} ({@link PuppetPlay}). */
    STAGE("stage", 5, 7, 2.2f, 3.4f, 1.25f),
    /** Der Schmuck des Thronsaals beim Hofball: ein hoher Kerzenleuchter, und eine Rosengirlande von Säule zu Säule (ihr Wert: wie lang sie ist, in Sechzehnteln). */
    CANDLES("candles", 1, 1, 0.55f, 1.8f, 0.55f),
    ROSES("roses", 4, 1, 4.0f, 0.3f, 0.3f);

    /** Die vier Spiele, in der Reihenfolge, in der sie ihren Platz suchen. */
    public static final java.util.List<FairProp> GAMES = java.util.List.of(PIES, STRIKER, SACKS, HORSESHOES);
    /** Was auf dem Jahrmarkt aufgebaut wird, in der Reihenfolge, in der es seinen Platz sucht. */
    public static final java.util.List<FairProp> STALLS = java.util.List.of(SWEETS, STAGE, ARMS, ANIMALS, FORTUNE, CLOTH, SPICES, MAPS);

    private final String id;
    public final int width;
    public final int depth;
    public final float boxWidth;
    public final float boxHeight;
    public final float boxDepth;

    FairProp(String id, int width, int depth, float boxWidth, float boxHeight, float boxDepth) {
        this.id = id;
        this.width = width;
        this.depth = depth;
        this.boxWidth = boxWidth;
        this.boxHeight = boxHeight;
        this.boxDepth = boxDepth;
    }

    public String id() {
        return this.id;
    }

    /** Eine Bude, hinter deren Theke jemand verkauft? */
    public boolean stall() {
        return this.ordinal() >= SWEETS.ordinal() && this.ordinal() <= MAPS.ordinal();
    }

    /** Gehört es zum Jahrmarkt? */
    public boolean market() {
        return this.ordinal() >= SWEETS.ordinal() && !this.ball();
    }

    /** Gehört es zum Hofball? */
    public boolean ball() {
        return this == CANDLES || this == ROSES;
    }

    public static FairProp of(int ordinal) {
        return values()[Math.floorMod(ordinal, values().length)];
    }
}
