package io.github.sirschrolli.kingdomsatwar.season;

import java.util.Locale;

/**
 * Die vier Jahreszeiten (seit 2.4.1): wie kalt es ist (um so viel sinkt oder steigt die Temperatur der gemäßigten Landschaften)
 * und welche Farben Gras und Laub annehmen.
 */
public enum Season {
    /** Frisches, helles Grün; so warm wie immer. */
    SPRING("spring", "fruehling", 0.0f, 0x95D865, 0.30f, 0x8AD452, 0.30f, 0x80A755, 0.0f),
    /** Sattes, dunkles Grün und etwas wärmer. */
    SUMMER("summer", "sommer", 0.1f, 0x4A962A, 0.25f, 0x3A8022, 0.25f, 0x80A755, 0.0f),
    /** Gelbes Gras, rotes, orangenes und goldenes Laub, die Birken golden – und kühler. */
    AUTUMN("autumn", "herbst", -0.15f, 0xC2AE55, 0.30f, 0xEB7F1F, 0.85f, 0xF0C030, 0.85f),
    /** Fahles Gras, welkes braunes Laub – und kalt: In den gemäßigten Landschaften schneit es, und die Seen frieren zu. */
    WINTER("winter", "winter", -0.7f, 0xB8BBA0, 0.55f, 0x7A5C3C, 0.62f, 0x9B8A66, 0.66f);

    /** Laub im Herbst: je Landschaft eins davon (rot, orange, golden). */
    private static final int[] AUTUMN_LEAVES = {0xD8401E, 0xEB7F1F, 0xE5B12A};

    private final String id;
    private final String command;
    /** Um so viel ändert sich die Temperatur gemäßigter Landschaften (unter 0,15 schneit es). */
    public final float temperature;
    private final int grass;
    private final float grassShare;
    private final int foliage;
    private final float foliageShare;
    private final int birch;
    private final float birchShare;

    Season(String id, String command, float temperature, int grass, float grassShare, int foliage, float foliageShare, int birch, float birchShare) {
        this.id = id;
        this.command = command;
        this.temperature = temperature;
        this.grass = grass;
        this.grassShare = grassShare;
        this.foliage = foliage;
        this.foliageShare = foliageShare;
        this.birch = birch;
        this.birchShare = birchShare;
    }

    /** Für Texte ({@code season.kingdomsatwar.<id>}). */
    public String id() {
        return this.id;
    }

    /** Der Name im Befehl ({@code /kaw jahreszeit herbst}). */
    public String command() {
        return this.command;
    }

    public Season next() {
        return values()[(this.ordinal() + 1) % 4];
    }

    public Season previous() {
        return values()[(this.ordinal() + 3) % 4];
    }

    public static Season byCommand(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (Season season : values()) {
            if (season.command.equals(lower) || season.id.equals(lower)) {
                return season;
            }
        }
        return null;
    }

    /** Das Gras dieser Jahreszeit (aus der Farbe der Landschaft). */
    int grass(int base) {
        return mix(base, this.grass, this.grassShare);
    }

    /** Das Laub dieser Jahreszeit; im Herbst je Landschaft rot, orange oder golden ({@code hue}: 0, 1 oder 2). */
    int foliage(int base, int hue) {
        return mix(base, this == AUTUMN ? AUTUMN_LEAVES[hue] : this.foliage, this.foliageShare);
    }

    /** Das trockene Laub am Boden: im Herbst rostiger, im Winter fahler. */
    int dryFoliage(int base) {
        return switch (this) {
            case AUTUMN -> mix(base, 0xC2662B, 0.30f);
            case WINTER -> mix(base, 0x8E7B62, 0.35f);
            default -> base;
        };
    }

    /** Die Birken (sonst immer gleich hellgrün): im Herbst golden, im Winter welk. */
    int birch(int base) {
        return mix(base, this.birch, this.birchShare);
    }

    /** Fichten bleiben grün – im Winter nur etwas dunkler und kälter. */
    int spruce(int base) {
        return this == WINTER ? mix(base, 0x48604F, 0.25f) : base;
    }

    /** Mischt zwei Farben (der Alphawert der ersten bleibt). */
    static int mix(int from, int to, float share) {
        if (share <= 0.0f) {
            return from;
        }
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * share);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * share);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * share);
        return (from & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
