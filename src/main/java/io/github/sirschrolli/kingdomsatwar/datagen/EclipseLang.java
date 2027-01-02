package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Sonnenfinsternis (3.7.0): was die Sterndeuter raunen, der Titel, das Ende, kein Schlaf, der Befehl. */
final class EclipseLang {
    private EclipseLang() {}

    static void register(HeroLang.Text text) {
        text.add("message.kingdomsatwar.eclipse.warning", "The stargazers whisper: before noon today, the moon will pass in front of the sun …",
                "Die Sterndeuter raunen: Heute Vormittag schiebt sich der Mond vor die Sonne …");
        text.add("message.kingdomsatwar.eclipse.begin", "The moon slides in front of the sun …", "Der Mond schiebt sich vor die Sonne …");
        text.add("title.kingdomsatwar.eclipse", "Solar Eclipse", "Sonnenfinsternis");
        text.add("title.kingdomsatwar.eclipse.subtitle", "Night falls at midday – the monsters awaken",
                "Mitten am Tag wird es Nacht – die Monster erwachen");
        text.add("message.kingdomsatwar.eclipse.over", "The sun returns.", "Die Sonne kehrt zurück.");
        text.add("message.kingdomsatwar.eclipse.no_sleep", "Nobody goes to bed at midday – not even in the darkness",
                "Mitten am Tag legt sich niemand schlafen – auch nicht in der Finsternis");
        text.add("command.kingdomsatwar.eclipse.on", "A solar eclipse is coming before noon", "Am Vormittag kommt eine Sonnenfinsternis");
        text.add("command.kingdomsatwar.eclipse.off", "The solar eclipse is called off", "Die Sonnenfinsternis bleibt aus");
    }
}
