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
        int[] weights = switch (style) {
            case TIMBER -> new int[] {26, 0, hills ? 20 : 6, wood ? 26 : 6, hills ? 22 : 14, 16, 0, 0, 10};
            case NORDIC -> new int[] {18, 0, hills ? 30 : 14, 34, 0, 6, 0, 0, 16};
            case CLAY -> new int[] {30, 0, hills ? 18 : 8, 0, 20, 22, 0, 0, 16};
            case STILT -> new int[] {26, 52, 0, 22, 0, 0, 0, 0, 0};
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
