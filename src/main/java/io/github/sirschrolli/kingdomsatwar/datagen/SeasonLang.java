package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Jahreszeiten (seit 2.4.1). */
final class SeasonLang {
    private SeasonLang() {}

    static void register(HeroLang.Text text) {
        text.add("season.kingdomsatwar.spring", "Spring", "Frühling");
        text.add("season.kingdomsatwar.summer", "Summer", "Sommer");
        text.add("season.kingdomsatwar.autumn", "Autumn", "Herbst");
        text.add("season.kingdomsatwar.winter", "Winter", "Winter");
        text.add("title.kingdomsatwar.season.spring", "The snow melts, the fields sprout.", "Der Schnee schmilzt, die Felder sprießen.");
        text.add("title.kingdomsatwar.season.summer", "Long, warm days.", "Lange, warme Tage.");
        text.add("title.kingdomsatwar.season.autumn", "The leaves are turning.", "Das Laub färbt sich.");
        text.add("title.kingdomsatwar.season.winter", "The first snow is falling.", "Der erste Schnee fällt.");
        text.add("message.kingdomsatwar.season.day", "%s – day %s of %s", "%s – Tag %s von %s");
        text.add("command.kingdomsatwar.season.now", "It is %s (day %s of %s).", "Es ist %s (Tag %s von %s).");
        text.add("command.kingdomsatwar.season.set", "It is now %s.", "Jetzt ist %s.");
        // seit 1.1: wie lang sie sind, lässt sich einstellen
        text.add("kingdomsatwar.configuration.seasonDays", "Length of a season", "Länge einer Jahreszeit");
        text.add("kingdomsatwar.configuration.seasonDays.tooltip",
                "How many days a season lasts (a year has four). When you change it, nothing jumps: the current season goes on from the same point.",
                "So viele Tage dauert eine Jahreszeit (ein Jahr hat vier). Beim Ändern springt nichts: Die laufende Jahreszeit geht an derselben Stelle "
                        + "weiter.");
    }
}
