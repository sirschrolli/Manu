package io.github.sirschrolli.kingdomsatwar.datagen;

/** Neue Texte zum Urmeer (seit 1.1; die älteren stehen im {@link ModLanguageProvider}). */
final class UrmeerLang {
    private UrmeerLang() {}

    static void register(HeroLang.Text text) {
        text.add("message.kingdomsatwar.urmeer_no_boats", "No boat stays afloat on the Primordial Sea", "Auf dem Urmeer hält sich kein Boot");
        text.add("message.kingdomsatwar.urmeer_boat_sinks", "Water is pouring into the boat!", "Das Boot läuft voll!");
    }
}
