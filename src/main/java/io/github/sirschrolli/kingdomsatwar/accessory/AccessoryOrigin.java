package io.github.sirschrolli.kingdomsatwar.accessory;

/**
 * Woher ein Stück Zubehör kommt (seit 1.0 Beta 11 ausdrücklich, zuvor aus Seltenheit und Liste erschlossen). Nur was
 * {@link #CRAFTED} ist, hat ein Rezept, kann ein Glücksfund sein und ist eine Belohnung.
 */
public enum AccessoryOrigin {
    /** An der Werkbank aus den Erzen und Funden der Welten. */
    CRAFTED,
    /** Ein Relikt: Jeder Hüter eines Wunders der Dimensionen trägt eines und lässt es manchmal fallen. */
    RELIC,
    /** Dungeonbeute: liegt nur in den Dungeons. */
    DUNGEON,
    /** Ein seltener Fund in den Truhen der Bauwerke seiner Welt (seit 1.0 Beta 11). */
    FOUND,
    /** Die seltene Beute eines Bosses (seit 1.0 Beta 11). */
    BOSS,
    /** Beim Händler im Dorf zu kaufen, teuer (seit 1.0 Beta 11). */
    MERCHANT,
    /** Nur von der Anführerin der Diebesgilde, für den, der sie besiegt (seit 2.0). */
    THIEVES
}
