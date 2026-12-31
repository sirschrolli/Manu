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
        text.add("message.kingdomsatwar.mind.tip.heard", "A monster has heard you and is coming to look. Sneaking is quiet, and in the dark or in tall grass it is harder to see you.",
                "Ein Monster hat dich gehört und sieht nach. Schleichen ist leise, und im Dunkeln oder im hohen Gras sieht es dich schlechter.");
        text.add("message.kingdomsatwar.mind.tip.tracked", "Something is following your trail. Water washes it away.", "Etwas folgt deiner Spur. Wasser verwischt sie.");
        text.add("message.kingdomsatwar.mind.tip.bleeding", "You are bleeding. Monsters nearby can smell it, even through walls.",
                "Du blutest. Das riechen Monster in der Nähe, sogar durch Wände.");
        text.add("kingdomsatwar.configuration.cleverMonsters", "Clever monsters", "Kluge Monster");
        text.add("kingdomsatwar.configuration.cleverMonsters.tooltip",
                "Monsters hear, see light, smell blood and follow tracks, they search and lurk, surround players and adapt during a fight. Off: they behave as in Minecraft. Applies to monsters loaded afterwards.",
                "Monster hören, sehen Licht, riechen Blut und folgen Spuren, sie suchen und lauern, umzingeln den Spieler und stellen sich im Kampf auf ihn ein. Aus: Sie verhalten sich wie in Minecraft. Gilt für Monster, die danach geladen werden.");
        text.add("kingdomsatwar.configuration.heroMoves", "New movements", "Neue Bewegungen");
        text.add("kingdomsatwar.configuration.heroMoves.tooltip",
                "All players walk, run, jump, climb, swim and ride with knees and elbows, and every kind of weapon is wielded in its own way. Off: the movements of Minecraft.",
                "Alle Spieler gehen, rennen, springen, klettern, schwimmen und reiten mit Knien und Ellbogen, und jede Waffe wird auf ihre Art geführt. Aus: die Bewegungen von Minecraft.");
        text.add("kingdomsatwar.configuration.heroHands", "New movements in first person", "Neue Bewegungen aus eigener Sicht");
        text.add("kingdomsatwar.configuration.heroHands.tooltip",
                "Shows the same strikes from your own eyes, with your hands on the weapon. Off: the hand of Minecraft.",
                "Zeigt dieselben Hiebe auch aus den eigenen Augen, mit den Händen an der Waffe. Aus: die Hand von Minecraft.");
        text.add("kingdomsatwar.configuration.monsterSigns", "Signs above monsters", "Zeichen über den Monstern");
        text.add("kingdomsatwar.configuration.monsterSigns.tooltip",
                "Briefly shows a sign above a monster's head: question mark (it heard something), exclamation mark (it spotted you), eye (it has seen through one of your tricks).",
                "Zeigt kurz ein Zeichen über dem Kopf eines Monsters: Fragezeichen (es hat etwas gehört), Ausrufezeichen (es hat dich entdeckt), Auge (es hat einen deiner Kniffe durchschaut).");
    }
}
