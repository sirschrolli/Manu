package io.github.sirschrolli.kingdomsatwar.vampire;

import net.minecraft.util.RandomSource;

/**
 * Namen der Vampirdörfer und ihrer Bewohner (seit 2.1): Dörfer heißen nach Nacht, Nebel, Raben und Stein („Rabenfels“,
 * „Nebelgrund“), die Bewohner tragen alte Namen aus dem Osten – manche mit einem Titel aus der Zeit, als sie noch Herren
 * über Land und Leute waren.
 */
public final class VampireNames {
    private static final String[] FIRST = {"Raben", "Nebel", "Nacht", "Schatten", "Blut", "Mond", "Krähen", "Grab", "Dorn", "Asch",
            "Schwarz", "Wolfs", "Eulen", "Distel", "Moder", "Kerzen", "Gruft", "Dämmer"};
    private static final String[] SECOND = {"fels", "grund", "moor", "stein", "tal", "hain", "burg", "wald", "brück", "heim", "eck", "bühl",
            "kuhl", "rode", "furt"};
    private static final String[] MALE = {"Vlad", "Radu", "Mircea", "Bogdan", "Anton", "Viktor", "Lucian", "Dragomir", "Casimir", "Konrad",
            "Lazar", "Stefan", "Emil", "Ignaz", "Valerian", "Wenzel", "Matei", "Sorin", "Corvin", "Lorenz"};
    private static final String[] FEMALE = {"Mirela", "Ilinca", "Carmilla", "Elisabeta", "Ludmila", "Viorica", "Raluca", "Sabina", "Theodora",
            "Irina", "Zorica", "Mara", "Nadja", "Vesna", "Livia", "Ottilie", "Morana", "Severina"};
    private static final String[] TITLE_MALE = {"Graf", "Baron", "Fürst", "Junker"};
    private static final String[] TITLE_FEMALE = {"Gräfin", "Baronin", "Fürstin"};

    private VampireNames() {}

    /** Der Name eines Vampirdorfs. */
    public static String village(RandomSource random) {
        String first = FIRST[random.nextInt(FIRST.length)];
        String second = SECOND[random.nextInt(SECOND.length)];
        return first + second;
    }

    /** Der Name eines Bewohners; jeder fünfte trägt noch seinen alten Titel. */
    public static String resident(RandomSource random, boolean feminine) {
        String name = feminine ? FEMALE[random.nextInt(FEMALE.length)] : MALE[random.nextInt(MALE.length)];
        if (random.nextInt(5) == 0) {
            String[] titles = feminine ? TITLE_FEMALE : TITLE_MALE;
            return titles[random.nextInt(titles.length)] + " " + name;
        }
        return name;
    }
}
