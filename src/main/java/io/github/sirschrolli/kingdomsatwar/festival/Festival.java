package io.github.sirschrolli.kingdomsatwar.festival;

import io.github.sirschrolli.kingdomsatwar.season.Season;
import java.util.Locale;
import net.minecraft.ChatFormatting;

/**
 * Die vier Dorffeste (seit 2.4.3), je eines in der Mitte jeder Jahreszeit: Maifest, Sonnwendfest, Erntedankfest und Lichterfest.
 * Jedes hat seine Farben (für die Wimpelketten über dem Dorfplatz), seinen Schmuck auf den Masten und seine Leckerei.
 */
public enum Festival {
    /** Im Frühling: Wimpel in Pastell, Blütenkränze auf den Masten; es gibt Maibowle. */
    MAY(Season.SPRING, "may", ChatFormatting.LIGHT_PURPLE, new int[] {0xF29AC0, 0xF6DD58, 0x8CCDF0, 0xF6F4EA, 0x98DC74}, 0xF2EFE4),
    /** Im Sommer: Rot, Orange und Gelb wie das Sonnwendfeuer, Laternen auf den Masten; es gibt Stockbrot. */
    MIDSUMMER(Season.SUMMER, "midsummer", ChatFormatting.GOLD, new int[] {0xD8342C, 0xF08A24, 0xF6D04D, 0xF4EEDC}, 0x6A4A30),
    /** Im Herbst: die Farben der Ernte, Kürbislaternen auf den Masten; es gibt Liebesäpfel. */
    HARVEST(Season.AUTUMN, "harvest", ChatFormatting.GOLD, new int[] {0xE07B24, 0x9A6430, 0xE8B83A, 0xA8302A, 0x78923E}, 0x5A4030),
    /** Im Winter: Rot, Weiß, Gold und Tannengrün, dazu Lichterketten; es gibt gebrannte Mandeln. */
    LIGHTS(Season.WINTER, "lights", ChatFormatting.AQUA, new int[] {0xF4F4F4, 0xC8282C, 0xE6C04A, 0x2F6B3A}, 0x3A3A3A);

    private final Season season;
    private final String id;
    private final ChatFormatting color;
    private final int[] pennants;
    private final int string;

    Festival(Season season, String id, ChatFormatting color, int[] pennants, int string) {
        this.season = season;
        this.id = id;
        this.color = color;
        this.pennants = pennants;
        this.string = string;
    }

    public Season season() {
        return this.season;
    }

    public String id() {
        return this.id;
    }

    /** Die Farbe des Fests in Nachrichten. */
    public ChatFormatting color() {
        return this.color;
    }

    /** Die Farben der Wimpel (der Reihe nach). */
    public int pennant(int index) {
        return this.pennants[Math.floorMod(index, this.pennants.length)];
    }

    /** Die Farbe der Schnur. */
    public int string() {
        return this.string;
    }

    /** Leuchten Lichterketten an den Schnüren? */
    public boolean lights() {
        return this == LIGHTS;
    }

    /** Der Übersetzungsschlüssel des Namens. */
    public String key() {
        return "festival.kingdomsatwar." + this.id;
    }

    /** Der Name im Befehl ({@code /kaw fest maifest}). */
    public String command() {
        return switch (this) {
            case MAY -> "maifest";
            case MIDSUMMER -> "sonnwendfest";
            case HARVEST -> "erntedankfest";
            case LIGHTS -> "lichterfest";
        };
    }

    /** Das Fest dieser Jahreszeit. */
    public static Festival of(Season season) {
        for (Festival festival : values()) {
            if (festival.season == season) {
                return festival;
            }
        }
        return MAY;
    }

    public static Festival byId(int ordinal) {
        Festival[] all = values();
        return all[Math.floorMod(ordinal, all.length)];
    }

    @Override
    public String toString() {
        return this.id.toUpperCase(Locale.ROOT);
    }
}
