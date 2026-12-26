package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import java.util.function.IntBinaryOperator;

/**
 * Das Gelände, auf dem ein Dorf geplant wird: im Spiel das des Geländegenerators ({@link VillageTerrain}), in Tests und
 * Vorführungen ebenes Land ({@link #flat}) oder eine Landschaft nach Formel ({@link #shaped}).
 */
interface VillageGround {
    /** Oberster fester Block (y). */
    int ground(int x, int z);

    /** Erste freie Höhe (über Wasser die Wasseroberfläche + 1). */
    int surface(int x, int z);

    boolean water(int x, int z);

    /** Wassertiefe (0 = trocken). */
    int waterDepth(int x, int z);

    int seaLevel();

    /** Darf hier ein Weg verlaufen (Land des Dorfs oder ein Fluss, über den eine Brücke führt)? */
    boolean allowed(int x, int z);

    /** Darf hier ein Gebäude stehen? */
    boolean buildable(int x, int z);

    /** Steht hier Wald (dann leben gern Holzfäller davon)? */
    default boolean wood(int x, int z) {
        return false;
    }

    /**
     * Ebenes, trockenes Land mit dem obersten Block bei {@code y}; bei {@code wet} steht überall flaches Wasser (für
     * Pfahldörfer): der Grund liegt dann zwei Blöcke unter der Wasseroberfläche.
     */
    static VillageGround flat(int y, int seaLevel, boolean wet) {
        return shaped((x, z) -> wet ? y - 2 : y, wet ? y + 1 : seaLevel);
    }

    /**
     * Eine Landschaft nach Formel (seit 1.0 Beta 17, für Tests: ein Hang, ein Ufer): {@code height} gibt den obersten festen Block, was unter
     * {@code seaLevel} liegt, steht unter Wasser.
     */
    static VillageGround shaped(IntBinaryOperator height, int seaLevel) {
        return new VillageGround() {
            @Override
            public int ground(int x, int z) {
                return height.applyAsInt(x, z);
            }

            @Override
            public int surface(int x, int z) {
                return Math.max(this.ground(x, z) + 1, seaLevel);
            }

            @Override
            public boolean water(int x, int z) {
                return this.ground(x, z) + 1 < seaLevel;
            }

            @Override
            public int waterDepth(int x, int z) {
                return Math.max(0, seaLevel - this.ground(x, z) - 1);
            }

            @Override
            public int seaLevel() {
                return seaLevel;
            }

            @Override
            public boolean allowed(int x, int z) {
                return true;
            }

            @Override
            public boolean buildable(int x, int z) {
                return true;
            }
        };
    }
}
