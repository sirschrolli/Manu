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
        // seit 2.0: Was die Monster im laufenden Kampf durchschaut haben, und die Schalter dazu
        text.add("message.kingdomsatwar.mind.arrows", "They have seen through your shots and dodge them", "Sie haben deine Schüsse durchschaut und weichen aus");
        text.add("message.kingdomsatwar.mind.leaps", "They know your leaping blows by now and step back", "Sie kennen deine Sprungschläge und weichen zurück");
        text.add("message.kingdomsatwar.mind.spells", "They have seen through your spells and dodge them", "Sie haben deine Zauber durchschaut und weichen aus");
        text.add("message.kingdomsatwar.mind.shield", "They have seen through your shield and will knock it aside",
                "Sie haben deinen Schild durchschaut und schlagen ihn beiseite");
        text.add("kingdomsatwar.configuration.cleverMonsters", "Clever monsters", "Kluge Monster");
        text.add("kingdomsatwar.configuration.cleverMonsters.tooltip",
                "Monsters hear, see light, smell blood and follow tracks, they search and lurk, surround players and adapt during a fight. Off: they behave as in Minecraft. Applies to monsters loaded afterwards.",
                "Monster hören, sehen Licht, riechen Blut und folgen Spuren, sie suchen und lauern, umzingeln den Spieler und stellen sich im Kampf auf ihn ein. Aus: Sie verhalten sich wie in Minecraft. Gilt für Monster, die danach geladen werden.");
        text.add("kingdomsatwar.configuration.monsterSigns", "Signs above monsters", "Zeichen über den Monstern");
        text.add("kingdomsatwar.configuration.monsterSigns.tooltip",
                "Briefly shows a sign above a monster's head: question mark (it heard something), exclamation mark (it spotted you), eye (it has seen through one of your tricks).",
                "Zeigt kurz ein Zeichen über dem Kopf eines Monsters: Fragezeichen (es hat etwas gehört), Ausrufezeichen (es hat dich entdeckt), Auge (es hat einen deiner Kniffe durchschaut).");
    }
}
