package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der Kampfstile (1.0 Beta 8): der Zustand, den der Rüstungsbrecher eines Monsters hinterlässt. (Die Angriffe selbst
 * haben keine Namen im Spiel – man erkennt sie an Haltung, Laut und Licht.)
 */
final class CombatLang {
    private CombatLang() {}

    static void register(HeroLang.Text text) {
        text.add("effect.kingdomsatwar.dented_armor", "Dented Armor", "Zerbeulte Rüstung");
        text.add("effect.kingdomsatwar.dented_armor.description", "A monster's blow has dented your armor: for a while it stops less",
                "Der Hieb eines Monsters hat den Panzer zerbeult: Eine Weile hält die Rüstung weniger ab");
    }
}
