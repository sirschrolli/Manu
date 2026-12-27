package io.github.sirschrolli.kingdomsatwar.riddle;

/**
 * Die Wahrzeichen einer Rätselkarte (seit 2.6.0): ein Steinmann, ein Steinkreis, ein toter Baum, eine Weglaterne – jedes mit einem
 * Rätselstein, der den Weg weiterweist.
 */
public enum Landmark {
    CAIRN("cairn"),
    STONE_CIRCLE("stone_circle"),
    DEAD_TREE("dead_tree"),
    WAYSIDE_CROSS("wayside_cross");

    /** So viele Verse beschreiben jedes Wahrzeichen (und den Schatz). */
    public static final int VERSES = 2;

    private final String id;

    Landmark(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public static Landmark of(int ordinal) {
        Landmark[] all = values();
        return all[Math.floorMod(ordinal, all.length)];
    }
}
