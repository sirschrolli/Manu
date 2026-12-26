package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import java.util.Locale;
import net.minecraft.util.RandomSource;

/**
 * Der Grundriss eines Dorfs – so sehen nicht alle Dörfer gleich aus:
 * <ul>
 *     <li><b>Haufendorf:</b> ein gepflasterter Platz, von dem drei oder vier Wege ausgehen, dazu Seitengassen;</li>
 *     <li><b>Straßendorf:</b> eine lange Dorfstraße mit einem kleinen Marktplatz in der Mitte und kurzen Quergassen;</li>
 *     <li><b>Angerdorf:</b> ein langer Anger (Wiese mit Teich, Bäumen und Brunnen), an beiden Seiten eine Straße, die
 *     Häuser schauen auf den Anger; an den Enden geht es hinaus (im Lehmland eine Oase);</li>
 *     <li><b>Rundling:</b> eine große runde Dorfwiese mit der Dorflinde, ringsum der Dorfring mit den Häusern, nur ein
 *     oder zwei Wege führen hinaus zu den Feldern;</li>
 * </ul>
 * und seit 1.0 Beta 17:
 * <ul>
 *     <li><b>Marktflecken:</b> ein kleines Städtchen hinter einer Mauer mit Toren und Ecktürmen, Markthalle am Platz, dicht an dicht hohe
 *     Häuser, die Felder draußen vor den Toren;</li>
 *     <li><b>Weiler:</b> eine Handvoll Höfe an einem gewundenen Weg;</li>
 *     <li><b>Uferdorf:</b> eine Gasse vom Platz ans Wasser, dort am Kai die Häuser der Fischer, Stege und Boote;</li>
 *     <li><b>Hangdorf:</b> Gassen, die dem Hang auf gleicher Höhe folgen, übereinander und mit Treppenwegen verbunden, gestützt von Mauern;</li>
 *     <li><b>Klosterdorf:</b> am Platz ein Kloster mit Kreuzgang und Garten, davor das Dorf, das von ihm lebt.</li>
 * </ul>
 * Pfahldörfer im Moor sind Haufen- oder Straßendörfer oder Weiler (für das Übrige fehlt dort der Boden). Die Reihenfolge steht im
 * Spielstand: Neue Grundrisse kommen hinten dazu.
 */
public enum VillageLayout {
    HAUFENDORF, STRASSENDORF, ANGERDORF, RUNDLING, MARKTFLECKEN, WEILER, UFERDORF, HANGDORF, KLOSTERDORF;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Taugt der Grundriss für diese Bauweise? */
    public boolean suits(VillageStyle style) {
        return style != VillageStyle.STILT || this == HAUFENDORF || this == STRASSENDORF || this == WEILER;
    }

    /** Wie {@link #suits(VillageStyle)}; Vampire ({@code night}) wohnen weder am Wasser noch im Kloster. */
    public boolean suits(VillageStyle style, boolean night) {
        return this.suits(style) && !(night && (this == UFERDORF || this == KLOSTERDORF));
    }

    /** Braucht der Grundriss ein besonderes Gelände (ein Ufer, einen Hang)? Dann entsteht er nur dort – auf ebenem Land nie. */
    public boolean needsSite() {
        return this == UFERDORF || this == HANGDORF;
    }

    /**
     * Die Reihenfolge, in der die Grundrisse hier versucht werden: nach den Gewohnheiten der Bauweise gewürfelt, wobei ein Ufer in der Nähe
     * ({@code shore}) und ein Hang ({@code slope}) meist das Dorf bestimmen. Der erste, der ins Gelände passt, wird gebaut.
     */
    static java.util.List<VillageLayout> order(VillageStyle style, boolean night, boolean shore, boolean slope, RandomSource random) {
        // Haufendorf, Straßendorf, Angerdorf, Rundling, Marktflecken, Weiler, Uferdorf, Hangdorf, Klosterdorf
        int[] weights = switch (style) {
            case TIMBER -> new int[] {17, 17, 15, 12, 15, 13, 0, 0, 11};
            case NORDIC -> new int[] {20, 20, 11, 15, 12, 16, 0, 0, 6};
            case CLAY -> new int[] {20, 17, 14, 11, 18, 11, 0, 0, 9};
            case STILT -> new int[] {42, 34, 0, 0, 0, 24, 0, 0, 0};
        };
        if (shore) {
            weights[UFERDORF.ordinal()] = 130;
        }
        if (slope) {
            weights[HANGDORF.ordinal()] = 110;
        }
        java.util.List<VillageLayout> left = new java.util.ArrayList<>();
        for (VillageLayout layout : values()) {
            if (weights[layout.ordinal()] > 0 && layout.suits(style, night)) {
                left.add(layout);
            }
        }
        java.util.List<VillageLayout> order = new java.util.ArrayList<>();
        while (!left.isEmpty()) {
            int total = 0;
            for (VillageLayout layout : left) {
                total += weights[layout.ordinal()];
            }
            int roll = random.nextInt(total);
            for (VillageLayout layout : left) {
                roll -= weights[layout.ordinal()];
                if (roll < 0) {
                    order.add(layout);
                    left.remove(layout);
                    break;
                }
            }
        }
        return order;
    }
}
