package io.github.sirschrolli.kingdomsatwar.bounty;

import net.minecraft.util.RandomSource;

/**
 * Die Namen der Bandenhauptleute (seit 2.3.2): ein alter Vorname und ein Beiname, wie man ihn in den Dörfern hinter vorgehaltener
 * Hand nennt – „Ulf der Rote“, „Hagen der Krumme“, „Gero der Stumme“.
 */
public final class BanditNames {
    private static final String[] FIRST = {"Ulf", "Jorg", "Hagen", "Bertram", "Konrad", "Lutz", "Wido", "Arno", "Gero", "Kunz", "Heinz", "Ebbo",
            "Rutger", "Volker", "Gunther", "Ortwin", "Diether", "Wolfram", "Siegbert", "Hartmut"};
    /** So viele Beinamen gibt es (die Texte stehen in der Sprachdatei). */
    public static final int EPITHETS = 14;

    private BanditNames() {}

    public static String first(RandomSource random) {
        return FIRST[random.nextInt(FIRST.length)];
    }

    public static int epithet(RandomSource random) {
        return random.nextInt(EPITHETS);
    }

    public static String epithetKey(int epithet) {
        return "bounty.kingdomsatwar.epithet." + Math.floorMod(epithet, EPITHETS);
    }
}
