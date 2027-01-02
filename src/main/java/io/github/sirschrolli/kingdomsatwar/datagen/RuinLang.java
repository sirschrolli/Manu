package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Flüchtlingen und geplünderten Dörfern (Teil 10). */
final class RuinLang {
    private RuinLang() {}

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.refugee", "Refugee", "Flüchtling");
        text.add("refugee.kingdomsatwar.role.elder.male", "Village Elder %s", "Dorfältester %s");
        text.add("refugee.kingdomsatwar.role.elder.female", "Village Elder %s", "Dorfälteste %s");
        text.add("refugee.kingdomsatwar.role.carpenter.male", "Carpenter %s", "Zimmermann %s");
        text.add("refugee.kingdomsatwar.role.carpenter.female", "Carpenter %s", "Zimmerfrau %s");
        // ---------------------------------------------------------------- das Dorf
        text.add("ruin.kingdomsatwar.struck", "Warriors from %1$s are burning the village of %2$s in %3$s! (%4$s)", "Krieger aus %1$s brennen das Dorf %2$s in %3$s nieder! (%4$s)");
        text.add("ruin.kingdomsatwar.where", "%1$s blocks %2$s, near %3$s / %4$s", "%1$s Blöcke %2$s, bei %3$s / %4$s");
        text.add("ruin.kingdomsatwar.enter", "%s lies in ruins. Talk to the village elder on the square.", "%s liegt in Trümmern. Sprich mit dem Dorfältesten auf dem Platz.");
        text.add("ruin.kingdomsatwar.in_the_way", "You are standing in the way – there will be a wall here in a moment.", "Du stehst im Weg – hier kommt gleich eine Wand hin.");
        text.add("ruin.kingdomsatwar.house_done", "A house in %1$s is standing again, the family is coming home. (%2$s to go)", "In %1$s steht ein Haus wieder, die Familie kehrt heim. (noch %2$s)");
        text.add("ruin.kingdomsatwar.last_house", "The last house in %1$s is standing again!", "In %1$s steht das letzte Haus wieder!");
        text.add("ruin.kingdomsatwar.thanks", "%1$s will never forget you: the traders there sell to you %2$s %% cheaper, and %3$s owes you a favour.",
                "%1$s wird dir das nie vergessen: Die Händler dort geben dir %2$s %% Rabatt, und %3$s schuldet dir einen Gefallen.");
        text.add("ruin.kingdomsatwar.begins", "That's enough! The carpenters in %s get to work.", "Das reicht! Die Zimmerleute in %s machen sich an die Arbeit.");
        text.add("ruin.kingdomsatwar.nothing", "You have nothing with you that they need.", "Du hast nichts dabei, was sie brauchen.");
        text.add("ruin.kingdomsatwar.poor", "You need %s for that.", "Dafür brauchst du %s.");
        text.add("ruin.kingdomsatwar.carpenter.busy", "%s has no time, the roof must be closed by evening.", "%s hat keine Zeit, bis zum Abend muss das Dach dicht sein.");
        text.add("ruin.kingdomsatwar.carpenter.idle", "%s is waiting for wood and stone. Talk to the village elder.", "%s wartet auf Holz und Stein. Sprich mit dem Dorfältesten.");
        text.add("ruin.kingdomsatwar.elder.stranger", "%s: Our village was in ruins, and good people rebuilt it.", "%s: Unser Dorf lag in Trümmern, und gute Leute haben es wieder aufgebaut.");
        text.add("ruin.kingdomsatwar.elder.friend", "%s: Good to see you, friend. Come back tomorrow!", "%s: Schön, dass du da bist. Komm morgen wieder vorbei!");
        text.add("ruin.kingdomsatwar.elder.gift", "%1$s gives you %2$s × %3$s.", "%1$s schenkt dir %2$s × %3$s.");
        text.add("gui.kingdomsatwar.ruin.title", "Rebuild the village", "Das Dorf wieder aufbauen");
        text.add("gui.kingdomsatwar.ruin.stand", "%1$s of %2$s houses stand", "%1$s von %2$s Häusern stehen");
        text.add("gui.kingdomsatwar.ruin.today", "Warriors from %s burnt the houses down today.", "Krieger aus %s haben die Häuser heute niedergebrannt.");
        text.add("gui.kingdomsatwar.ruin.yesterday", "Warriors from %s burnt the houses down yesterday.", "Krieger aus %s haben die Häuser gestern niedergebrannt.");
        text.add("gui.kingdomsatwar.ruin.days", "Warriors from %1$s burnt the houses down %2$s days ago.", "Krieger aus %1$s haben die Häuser vor %2$s Tagen niedergebrannt.");
        text.add("gui.kingdomsatwar.ruin.give", "Give materials", "Material geben");
        text.add("gui.kingdomsatwar.ruin.give.tip", "Everything you carry that the next house still needs: logs, planks, stone, bread", "Alles, was du dabeihast und dem nächsten Haus noch fehlt: Stämme, Bretter, Stein, Brot");
        text.add("gui.kingdomsatwar.ruin.give.none", "You carry neither wood nor stone nor bread.", "Du hast weder Holz noch Stein noch Brot dabei.");
        text.add("gui.kingdomsatwar.ruin.pay", "Pay for the rest", "Den Rest bezahlen");
        text.add("gui.kingdomsatwar.ruin.pay.tip", "The elder buys what the next house still needs from the neighbouring villages.", "Der Dorfälteste kauft in den Nachbardörfern ein, was dem nächsten Haus noch fehlt.");
        text.add("gui.kingdomsatwar.ruin.done", "Stands again", "Steht wieder");
        text.add("gui.kingdomsatwar.ruin.building", "Building: %s %%", "Im Bau: %s %%");
        text.add("gui.kingdomsatwar.ruin.enough", "Nothing is missing any more. Now the carpenters have to work.", "Es fehlt nichts mehr. Jetzt sind die Zimmerleute dran.");
        for (String[] house : new String[][] {{"house_small", "Small cottage", "Kleine Hütte"}, {"house", "House", "Wohnhaus"}, {"house_large", "Large house", "Großes Haus"}, {"bakery", "Bakery", "Backhaus"},
                {"butchery", "Butcher's shop", "Metzgerei"}, {"tannery", "Tannery", "Gerberei"}, {"bowyer", "Bowyer's shop", "Bognerei"}, {"herb_house", "Herbalist's house", "Kräuterhaus"},
                {"scriptorium", "Scriptorium", "Schreibstube"}, {"barn", "Barn", "Scheune"}, {"farmstead", "Farmstead", "Bauernhof"}, {"smithy", "Smithy", "Schmiede"}, {"masonry", "Mason's yard", "Steinmetzerei"},
                {"smokehouse", "Smokehouse", "Räucherhaus"}}) {
            text.add("gui.kingdomsatwar.ruin.house." + house[0], house[1], house[2]);
        }
        // ---------------------------------------------------------------- die Flüchtlinge
        text.add("refugee.kingdomsatwar.coming", "Refugees from %1$s are coming to %2$s with all they could save.", "Flüchtlinge aus %1$s kommen nach %2$s, mit allem, was sie retten konnten.");
        text.add("refugee.kingdomsatwar.asking", "%1$s and the others from %2$s are waiting at your banner. They ask to be taken in.", "%1$s und die anderen aus %2$s warten an deinem Banner. Sie bitten um Aufnahme.");
        text.add("refugee.kingdomsatwar.gave_up", "Nobody spoke to the refugees from %s. They move on.", "Niemand hat mit den Flüchtlingen aus %s gesprochen. Sie ziehen weiter.");
        text.add("refugee.kingdomsatwar.no_bed_left", "There was no bed for the people from %s. They move on.", "Für die Leute aus %s gab es kein Bett. Sie ziehen weiter.");
        text.add("refugee.kingdomsatwar.road", "%s is tired and only wants to reach the banner.", "%s ist müde und will nur noch bis zum Banner.");
        text.add("refugee.kingdomsatwar.leaving", "%s walks on without a word.", "%s geht ohne ein Wort weiter.");
        text.add("refugee.kingdomsatwar.leaving.fed", "%s waves to you. Now it's off home, to rebuild.", "%s winkt dir zu. Jetzt geht es heim, wieder aufbauen.");
        text.add("refugee.kingdomsatwar.not_you", "%1$s is waiting for an answer from %2$s.", "%1$s wartet auf eine Antwort von %2$s.");
        text.add("refugee.kingdomsatwar.sent_away", "You send the people from %s away. Word gets around.", "Du schickst die Leute aus %s fort. So etwas spricht sich herum.");
        text.add("refugee.kingdomsatwar.taken_in", "%1$s breathes a sigh of relief: They may stay in %2$s!", "%1$s atmet auf: Sie dürfen in %2$s bleiben!");
        text.add("refugee.kingdomsatwar.need_beds", "%s more beds are needed. Until then they sleep at the banner (a week at most).", "Es fehlen noch %s Betten. Bis dahin schlafen sie am Banner (höchstens eine Woche).");
        text.add("refugee.kingdomsatwar.citizen", "%1$s is now a citizen of %2$s (%3$s).", "%1$s gehört jetzt zu %2$s (%3$s).");
        text.add("refugee.kingdomsatwar.no_food", "You need %s pieces of food for that.", "Dafür brauchst du %s Stück Essen.");
        text.add("refugee.kingdomsatwar.fed", "%1$s thanks you. With full stomachs they move on.", "%1$s dankt dir. Gestärkt ziehen sie weiter.");
        text.add("refugee.kingdomsatwar.fed.home", "%1$s thanks you. They return to %2$s and will lend a hand when it is rebuilt.", "%1$s dankt dir. Sie kehren nach %2$s zurück und packen mit an, wenn es wieder aufgebaut wird.");
        text.add("refugee.kingdomsatwar.secret.village", "%1$s tells you where %2$s is: %3$s. If someone helped with wood and stone, the village could be rebuilt.",
                "%1$s erzählt, wo %2$s liegt: %3$s. Mit etwas Holz und Stein ließe sich das Dorf wieder aufbauen.");
        text.add("refugee.kingdomsatwar.secret.captain", "%1$s saw who gave the order: %2$s (%3$s).", "%1$s hat gesehen, wer den Befehl gab: %2$s (%3$s).");
        String[][] kids = {{"%s wants to become a knight.", "%s will später Ritter werden."}, {"%s has found a beetle and shows it to you.", "%s hat einen Käfer gefunden und zeigt ihn dir."},
                {"%s asks if dragons really breathe fire.", "%s fragt, ob Drachen wirklich Feuer spucken."}, {"%s has no time, they are playing tag!", "%s hat keine Zeit, sie spielen Fangen!"}};
        for (int i = 0; i < kids.length; i++) {
            text.add("refugee.kingdomsatwar.kid." + i, kids[i][0], kids[i][1]);
        }
        text.add("gui.kingdomsatwar.refugees.title", "Refugees", "Flüchtlinge");
        text.add("gui.kingdomsatwar.refugees.from", "Refugees from %s", "Flüchtlinge aus %s");
        text.add("gui.kingdomsatwar.refugees.people", "%1$s adults, %2$s children", "%1$s Erwachsene, %2$s Kinder");
        text.add("gui.kingdomsatwar.refugees.plea.0", "“Warriors from %1$s have burnt down our village %2$s. We only have what we can carry. May we stay with you?”",
                "„Krieger aus %1$s haben unser Dorf %2$s niedergebrannt. Wir haben nur noch, was wir tragen. Dürfen wir bei euch bleiben?“");
        text.add("gui.kingdomsatwar.refugees.plea.1", "“We walked for three days. %2$s is no more, the riders from %1$s came at night. The children cannot go on. Do you have a roof for us?”",
                "„Drei Tage sind wir gelaufen. %2$s gibt es nicht mehr, die Reiter aus %1$s kamen in der Nacht. Die Kinder können nicht mehr. Habt ihr ein Dach für uns?“");
        text.add("gui.kingdomsatwar.refugees.plea.2", "“We can work, all of us. We only need a place to sleep. In %2$s there is none left since %1$s came.”",
                "„Wir können arbeiten, jeder von uns. Wir brauchen nur einen Platz zum Schlafen. In %2$s gibt es keinen mehr, seit %1$s da war.“");
        text.add("gui.kingdomsatwar.refugees.waits", "“Thank you for letting us stay! As soon as there are beds for everyone, we will pitch in.”", "„Danke, dass wir bleiben dürfen! Sobald es Betten für alle gibt, packen wir mit an.“");
        text.add("gui.kingdomsatwar.refugees.beds", "You have enough beds: %2$s are free, they need %1$s.", "Betten hast du genug: %2$s sind frei, sie brauchen %1$s.");
        text.add("gui.kingdomsatwar.refugees.beds.missing", "They need %1$s beds, %2$s are free. Until then they sleep at the banner.", "Sie brauchen %1$s Betten, %2$s sind frei. Bis dahin schlafen sie am Banner.");
        text.add("gui.kingdomsatwar.refugees.where", "Their village: %s", "Ihr Dorf: %s");
        text.add("gui.kingdomsatwar.refugees.take_in", "Take them in", "Aufnehmen");
        text.add("gui.kingdomsatwar.refugees.take_in.tip", "They become citizens without a hiring fee, and their children live in your settlement. Your reputation rises.",
                "Sie werden Bürger, ohne dass du sie bezahlen musst, und ihre Kinder leben in deiner Siedlung. Dein Ansehen steigt.");
        text.add("gui.kingdomsatwar.refugees.feed", "Feed them", "Verpflegen");
        text.add("gui.kingdomsatwar.refugees.feed.tip", "%1$s pieces of food (you have %2$s). They return to their village and help to rebuild it. Your reputation rises.",
                "%1$s Stück Essen (du hast %2$s). Sie gehen zurück in ihr Dorf und helfen beim Wiederaufbau. Dein Ansehen steigt.");
        text.add("gui.kingdomsatwar.refugees.send_away", "Send them away", "Fortschicken");
        text.add("gui.kingdomsatwar.refugees.send_away.tip", "They move on. Your reputation drops.", "Sie ziehen weiter. Dein Ansehen sinkt.");
        text.add("ruin.kingdomsatwar.command.raid", "Raiders are on their way. It takes a moment until they find a village.", "Plünderer sind unterwegs. Es dauert einen Moment, bis sie ein Dorf finden.");
        text.add("ruin.kingdomsatwar.command.town", "You need a settlement for that.", "Dafür brauchst du eine Siedlung.");
    }
}
