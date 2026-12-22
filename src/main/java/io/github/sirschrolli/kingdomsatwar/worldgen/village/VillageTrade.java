package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import java.util.Locale;
import net.minecraft.util.RandomSource;

/**
 * Wovon ein Dorf lebt (seit 1.0 Beta 17). Der Grundriss sagt, wie die Wege laufen – das Gewerbe, was an ihnen steht: Im Bauerndorf Felder,
 * Weide, Mühle und Scheune, bei den Winzern Reben und Kelter, bei den Bergleuten ein Stollen und die Hütten der Steinmetze, bei den
 * Holzfällern ein Sägewerk zwischen Blockhäusern, bei den Fischern Räucherhaus, Netze und Stege. So sind auch zwei Straßendörfer nicht
 * dasselbe Dorf.
 */
public enum VillageTrade {
    FARMERS, FISHERS, MINERS, LOGGERS, VINTNERS, ORCHARDS, TRADERS, MONKS, SHEPHERDS;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Ein Gewerbe, das zu Land und Leuten passt: {@code wood} – Wald, {@code hills} – bergiges Land. Marktflecken, Uferdörfer und Klosterdörfer
     * haben ihres schon.
     */
    static VillageTrade pick(VillageStyle style, VillageLayout layout, boolean night, boolean wood, boolean hills, RandomSource random) {
        switch (layout) {
            case MARKTFLECKEN -> {
                return TRADERS;
            }
            case UFERDORF -> {
                return FISHERS;
            }
            case KLOSTERDORF -> {
                return MONKS;
            }
            default -> {
            }
        }
        if (night) {
            return FARMERS;
        }
        // Bauern, Fischer, Bergleute, Holzfäller, Winzer, Obstbauern, Händler, Mönche, Schäfer
        // (Obstbauern gibt es erst, wenn eine Obstwiese gezeichnet ist; ihr Platz in der Liste bleibt für den Spielstand frei)
        int[] weights = switch (style) {
            case TIMBER -> new int[] {30, 0, hills ? 20 : 8, wood ? 28 : 8, hills ? 24 : 18, 0, 0, 0, 14};
            case NORDIC -> new int[] {20, 0, hills ? 30 : 14, 36, 0, 0, 0, 0, 18};
            case CLAY -> new int[] {34, 0, hills ? 20 : 10, 0, 28, 0, 0, 0, 22};
            case STILT -> new int[] {34, 66, 0, 0, 0, 0, 0, 0, 0};
        };
        // am Hang wachsen Reben, kein Korn
        if (layout == VillageLayout.HANGDORF && style != VillageStyle.NORDIC) {
            weights[VINTNERS.ordinal()] += 30;
        }
        int total = 0;
        for (int w : weights) {
            total += w;
        }
        int roll = random.nextInt(total);
        for (VillageTrade trade : values()) {
            roll -= weights[trade.ordinal()];
            if (roll < 0) {
                return trade;
            }
        }
        return FARMERS;
    }
}
