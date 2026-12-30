package io.github.sirschrolli.kingdomsatwar.client.sound;

/**
 * Ein Klang der Mod, der selbst weiß, wie er ankommt (seit 2.0): Er hat schon berechnet, aus welcher Richtung und auf welchem Weg er zu hören
 * ist. Der Raumklang ({@link SpatialSound}) gibt ihm Hall und dämpft ihn nach {@link #dull} – auch noch, während er spielt.
 */
public interface Heard {
    /** Wie dumpf: 0 klar, 1 wie durch dicken Fels. */
    float dull();

    /** Wie viel davon in den Hall geht (0 bis 1). */
    default float echo() {
        return 1.0f;
    }

    /** Klingt er unter Wasser? Dann hört man ihn beim Tauchen klar und vom Ufer aus nur dumpf. */
    default boolean sunk() {
        return false;
    }

    /** Schleifen beginnen an dieser Stelle (0 bis 1 der Länge) – sonst klängen vier gleiche ringsum wie eine einzige in der Mitte. */
    default float start() {
        return 0.0f;
    }
}
