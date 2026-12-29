package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

/**
 * Einer aus der Familie der Zombies (seit 2.0): Wiedergänger, Mumie, Wasserleiche, untoter Dorfbewohner und Moderborstling. Sie gehen, schlagen,
 * taumeln und fallen auf dieselbe Weise (siehe {@link ZombieMotor}).
 */
public interface Shambler {
    ZombieMotor motor();

    /** Wessen Glieder das sind, wenn sie abfallen: seine Art und seine Gestalt. */
    LimbLook limbs();

    /**
     * Woher ein abgefallenes Glied stammt.
     *
     * @param kind die Art, siehe {@link Kind}
     * @param look die Gestalt innerhalb der Art (beim untoten Dorfbewohner Beruf mal acht plus Gesicht)
     */
    record LimbLook(Kind kind, int look) {}

    /** Die Arten. Die Reihenfolge geht übers Netz – neue nur hinten anhängen. */
    enum Kind {
        REVENANT(0x7E9A2E), MUMMY(0xB59A4A), DROWNED(0x2E7A6A), VILLAGER(0x7E9A2E), BRISTLING(0xA8641E);

        /** Farbe ihrer Galle. */
        public final int bile;

        Kind(int bile) {
            this.bile = bile;
        }

        public static Kind byId(int id) {
            Kind[] all = values();
            return id >= 0 && id < all.length ? all[id] : REVENANT;
        }
    }
}
