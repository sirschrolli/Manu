package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Locale;

/**
 * Die drei Kochstellen der großen Küche (1.0 Beta 9): am Küchenherd kocht man im Topf und brät in der Pfanne, im Backofen
 * backt man Brot, Kuchen, Braten und Aufläufe, am Schneidebrett richtet man Salate, Sushi und kalte Platten an.
 */
public enum Station {
    STOVE,
    OVEN,
    BOARD;

    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Der Name im Fenster („Küchenherd“, „Backofen“, „Schneidebrett“). */
    public String translationKey() {
        return "kitchen.kingdomsatwar.station." + this.key();
    }

    public static Station byIndex(int index) {
        Station[] all = values();
        return all[Math.floorMod(index, all.length)];
    }
}
