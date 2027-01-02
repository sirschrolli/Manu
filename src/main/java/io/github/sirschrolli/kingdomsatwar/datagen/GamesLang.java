package io.github.sirschrolli.kingdomsatwar.datagen;

/** Die Große Arena und ihre Spiele (seit 2.0). */
final class GamesLang {
    private GamesLang() {}

    private static final String G = "games.kingdomsatwar.";

    static void register(WarLang.Text text) {
        // ---- der Bau
        text.add("building.kingdomsatwar.grand_arena", "Grand Arena", "Große Arena");
        text.add("building.kingdomsatwar.grand_arena.description", "Duels, beast hunts and tournaments before hundreds of spectators. One per settlement",
                "Zweikämpfe, Bestienhatz und Turniere vor Hunderten Zuschauern. Eine je Siedlung");
        text.add("building.kingdomsatwar.grand_arena.design.0", "Stone oval with sun sails", "Steinernes Oval mit Sonnensegeln");
        text.add("gui.kingdomsatwar.town.build.page.wonders", "Wonders", "Wunder");
        text.add("message.kingdomsatwar.town.place.only_one", "Your settlement already has this wonder", "Dieses Wunder hat deine Siedlung schon");
        // ---- Dinge und Wesen
        text.add("entity.kingdomsatwar.arena_crowd", "Spectators", "Zuschauer");
        text.add("item.kingdomsatwar.arena_laurel", "Victor's Laurel", "Siegerkranz");
        text.add("lore.kingdomsatwar.arena_laurel.1", "Gilded laurel for the champion of the arena", "Vergoldeter Lorbeer für den Besten der Arena");
        text.add("lore.kingdomsatwar.arena_laurel.2", "Wear it on your head: two more hearts and a little luck", "Auf dem Kopf zu tragen: zwei Herzen mehr und ein wenig Glück");
        // ---- Untertitel
        text.add("subtitles.kingdomsatwar.games.crowd.murmur", "Crowd murmurs", "Menge murmelt");
        text.add("subtitles.kingdomsatwar.games.crowd.cheer", "Crowd cheers", "Menge jubelt");
        text.add("subtitles.kingdomsatwar.games.crowd.clap", "Crowd claps", "Menge klatscht");
        text.add("subtitles.kingdomsatwar.games.crowd.boo", "Crowd boos", "Menge buht");
        text.add("subtitles.kingdomsatwar.games.crowd.gasp", "Crowd gasps", "Menge hält den Atem an");
        text.add("subtitles.kingdomsatwar.games.crowd.stomp", "Crowd stomps", "Menge stampft");
        text.add("subtitles.kingdomsatwar.games.gong", "Gong sounds", "Gong ertönt");
        text.add("subtitles.kingdomsatwar.games.gate_up", "Barred gate swings open", "Gittertor schwingt auf");
        text.add("subtitles.kingdomsatwar.games.gate_down", "Barred gate slams shut", "Gittertor fällt zu");
        // ---- die Kämpfer
        text.add("entity.kingdomsatwar.gladiator", "Arena Fighter", "Arenakämpfer");
        text.add("entity.kingdomsatwar.arena_axe", "Flying Axe", "Fliegende Axt");
        text.add("entity.kingdomsatwar.arena_prop", "Arena Gate", "Arenator");
        fighter(text, "baecker", "Bartel the Baker", "Bartel der Bäcker", "He kneads everyone", "Er knetet sie alle durch",
                "Bartel gets up at three in the morning and is in a bad mood from then on. His bread peel is as long as a halberd.", "Bartel steht um drei Uhr früh auf und hat ab da schlechte Laune. Sein Brotschieber ist so lang wie eine Hellebarde.",
                "When he reaches into the flour sack, get out from in front of him.", "Greift er in den Mehlsack, dann geh ihm aus dem Weg.",
                "Bartel the Baker. Today's special: you, kneaded twice.", "Bartel der Bäcker. Heute im Angebot: du, zweimal durchgeknetet.");
        fighter(text, "kessel", "Kettle Kunz", "Kessel-Kunz", "Dinner is served", "Es ist angerichtet",
                "A tinker. He wears what he couldn't sell: kettle, baking tray, pot lid. Hardly anything gets through.", "Ein Kesselflicker. Er trägt, was er nicht losgeworden ist: Kessel, Backblech, Topfdeckel. Da geht kaum etwas durch.",
                "When he drums on his lid, crouch and cover your ears.", "Trommelt er auf den Deckel, dann duck dich und halt dir die Ohren zu.",
                "Kettle Kunz. An entire kitchen with arms and legs.", "Kessel-Kunz. Eine ganze Küche mit Armen und Beinen.");
        fighter(text, "netz", "Jutta of the Nets", "Netz-Jutta", "Nobody slips through her net", "Ihr geht jeder ins Netz",
                "A fisherwoman. Her trident is longer than your patience, so get in close.", "Eine Fischerin. Ihr Dreizack ist länger als dein Geduldsfaden, also geh nah heran.",
                "When she whirls the net over her head, step aside.", "Schwingt sie das Netz über dem Kopf, dann tritt zur Seite.",
                "Jutta of the Nets. Smells of fish. Fights like a shark.", "Netz-Jutta. Riecht nach Fisch. Kämpft wie ein Hai.");
        fighter(text, "fuchs", "Reynard the Fox", "Reineke der Fuchs", "Here, there, gone", "Hier, da, weg",
                "Two knives and not a shred of decency. The crowd boos him, and he loves it.", "Zwei Messer und kein bisschen Anstand. Die Leute buhen ihn aus, und er liebt es.",
                "He dodges left, right, left. The stab comes straight.", "Er schlägt Haken: links, rechts, links. Der Stich kommt geradeaus.",
                "Reynard the Fox. Count your fingers after shaking his hand.", "Reineke der Fuchs. Zähl nach dem Händeschütteln deine Finger.");
        fighter(text, "eber", "Borke the Boar", "Borke der Eber", "He felled the tree himself", "Den Baum hat er selbst gefällt",
                "Nobody knows his real name. Those who asked him now walk with a stick.", "Seinen richtigen Namen kennt keiner. Die ihn gefragt haben, gehen jetzt am Stock.",
                "When he lifts the log over his head, be ready to jump.", "Hebt er den Stamm über den Kopf, dann mach dich bereit zu springen.",
                "Borke the Boar. That is not a hammer. That is half a forest.", "Borke der Eber. Das ist kein Hammer. Das ist ein halber Wald.");
        fighter(text, "nord", "Isgard of the North", "Isgard die Nordfrau", "Two axes, no questions", "Zwei Äxte, keine Fragen",
                "She came by ship, in winter, rowing alone. She finds our weather lovely.", "Sie kam mit dem Schiff, im Winter, allein gerudert. Unser Wetter findet sie herrlich.",
                "Her axes come back. Watch your back.", "Ihre Äxte kommen zurück. Pass auf deinen Rücken auf.",
                "Isgard of the North. She has brought two axes. One is for you.", "Isgard die Nordfrau. Sie hat zwei Äxte dabei. Eine ist für dich.");
        fighter(text, "turm", "Veit Skyhigh", "Veit Himmelhoch", "Mind the feathers", "Achtung, Federn",
                "The feathers on his helmet cost more than your horse. Don't laugh. He can fight.", "Die Federn auf seinem Helm haben mehr gekostet als dein Pferd. Lach nicht. Er kann fechten.",
                "When he plants his halberd in the sand, he is about to land on you.", "Stemmt er die Hellebarde in den Sand, dann landet er gleich auf dir.",
                "Veit Skyhigh. The hat arrives first. Then the halberd.", "Veit Himmelhoch. Erst kommt der Hut. Dann die Hellebarde.");
        fighter(text, "fecht", "Fencing Master Alberich", "Fechtmeister Alberich", "He has all day", "Er hat den ganzen Tag Zeit",
                "He taught half of those in here. The other half he taught a lesson.", "Die Hälfte von denen hier hat er unterrichtet. Der anderen Hälfte hat er eine Lehre erteilt.",
                "When he holds the sword beside his head, do nothing. Just wait.", "Hält er das Schwert neben den Kopf, dann tu nichts. Warte.",
                "Fencing Master Alberich. He corrects mistakes. In red.", "Fechtmeister Alberich. Er korrigiert Fehler. Mit Rot.");
        fighter(text, "loewe", "Leonard the Lion", "Leonhard der Löwe", "The champion", "Der Champion",
                "Undefeated. When he comes in, even the boos stop.", "Unbesiegt. Wenn er hereinkommt, hören sogar die Buhrufe auf.",
                "He leaps three times. So you jump three times.", "Er springt dreimal. Also springst du auch dreimal.",
                "Leonard the Lion. Undefeated. You could still go home.", "Leonhard der Löwe. Unbesiegt. Noch könntest du nach Hause gehen.");
        text.add("entity.kingdomsatwar.arena_meister", "Master Gunther", "Meister Gunther");
        // ---- was in der Arena geschieht
        text.add(G + "favour", "Favour of the crowd", "Gunst der Menge");
        text.add(G + "enter", "The stands are filling. Go through the gate onto the sand!", "Die Ränge füllen sich. Geh durch das Tor auf den Sand!");
        text.add(G + "late", "You didn't come. The people are going home.", "Du bist nicht gekommen. Die Leute gehen nach Hause.");
        text.add(G + "back", "Back onto the sand!", "Zurück auf den Sand!");
        text.add(G + "fled", "You ran away. They won't forget that in a hurry.", "Du bist davongelaufen. Das vergessen sie nicht so schnell.");
        text.add(G + "spared", "You fall. The crowd grants you your life.", "Du fällst. Die Menge schenkt dir das Leben.");
        text.add(G + "won", "You have beaten %s! Prize money: %s", "Gewonnen! %s kniet vor dir. Preisgeld: %s");                 // (Namen mit Beinamen nie in den Wenfall: „gegen Bartel der Bäcker“ klingt falsch)
        text.add(G + "won.fame", "You have beaten %s! There is no more prize money today, only fame.", "Gewonnen! %s kniet vor dir. Preisgeld gibt es heute keins mehr, nur Ruhm.");
        text.add(G + "hunt.enter", "Beast hunt! Everyone on the sand when the gate falls shut fights together.", "Bestienhatz! Wer auf dem Sand steht, wenn das Gitter zufällt, kämpft mit.");
        text.add(G + "hunt.round", "Round %s of %s: %s", "Runde %s von %s: %s");
        text.add(G + "hunt.beast.1", "Wolves", "Wölfe");
        text.add(G + "hunt.beast.2", "Wild boars", "Wildschweine");
        text.add(G + "hunt.beast.3", "Bears", "Bären");
        text.add(G + "hunt.beast.4", "Spiders", "Spinnen");
        text.add(G + "hunt.beast.5", "The monster", "Das Ungeheuer");
        text.add(G + "hunt.won", "All five rounds! Prize money: %s", "Alle fünf Runden geschafft! Preisgeld: %s");
        text.add(G + "hunt.won.fame", "All five rounds! There is no more prize money today, only fame.", "Alle fünf Runden geschafft! Preisgeld gibt es heute keins mehr, nur Ruhm.");
        text.add(G + "hunt.lost", "It ended in round %s.", "In Runde %s war Schluss.");
        text.add(G + "hunt.lost.paid", "It ended in round %s. Prize money: %s", "In Runde %s war Schluss. Preisgeld: %s");
        text.add(G + "joust.quarter", "Quarter-final", "Viertelfinale");
        text.add(G + "joust.semi", "Semi-final", "Halbfinale");
        text.add(G + "joust.final", "Final", "Finale");
        text.add(G + "joust.enter", "%s! Go through the gate onto the sand.", "%s! Geh durch das Tor auf den Sand.");
        text.add(G + "joust.next", "%s: you against %s", "%s: Jetzt wartet %s auf dich");
        text.add(G + "joust.next.over", "%s: you against %s, who has just knocked out %s", "%s: Jetzt wartet %s auf dich. Ausgeschieden ist %s");
        text.add(G + "joust.won", "You have beaten %s! Catch your breath.", "Gewonnen! %s kniet vor dir. Hol kurz Luft.");
        text.add(G + "joust.cup", "You have won the tournament! Prize money: %s", "Du hast das Turnier gewonnen! Preisgeld: %s");
        text.add(G + "joust.cup.fame", "You have won the tournament! There is no more prize money today, only fame.", "Du hast das Turnier gewonnen! Preisgeld gibt es heute keins mehr, nur Ruhm.");
        text.add(G + "tourney.semi", "Semi-final: %s against %s", "Halbfinale: %s und %s");
        text.add(G + "tourney.final", "Final: %s against %s", "Finale: %s und %s");
        text.add(G + "tourney.bets", "Bets are open for another %s seconds", "Noch %s Sekunden lang kannst du wetten");
        text.add(G + "tourney.right", "%s wins, and so do you: %s", "%s gewinnt, und du auch: %s");
        text.add(G + "tourney.wrong", "%s wins. Your money is gone.", "%s gewinnt. Dein Geld ist weg.");
        text.add(G + "command.built", "The Grand Arena stands. The arena master is waiting outside the gate.", "Die Große Arena steht. Vor dem Tor wartet der Arenameister.");
        text.add(G + "command.none", "You are not at an arena, or nothing is going on there", "Du stehst bei keiner Arena, oder dort läuft gerade nichts");
        text.add(G + "command.busy", "A fight is already on", "Dort wird schon gekämpft");
        text.add(G + "command.who", "Nobody by that name fights here", "So heißt hier kein Kämpfer");
        text.add(G + "command.anew", "You are starting at the bottom of the ladder again", "Du fängst auf der Leiter wieder ganz unten an");
        // ---- der Arenameister
        String t = G + "talk.";
        text.add(t + "title", "Grand Arena", "Große Arena");
        text.add(t + "role", "Arena Master", "Arenameister");
        text.add(t + "first", "Welcome, %1$s. Nine fighters, one ladder, and right at the top stands the Lion. %3$s people would come to see you fail. Or not.",
                "Willkommen, %1$s. Neun Kämpfer, eine Leiter, und ganz oben steht der Löwe. %3$s Leute kämen, um dich scheitern zu sehen. Oder auch nicht.");
        text.add(t + "hello", "There you are, %1$s. You have beaten %2$s of the nine. Tonight I could fill %3$s seats.", "Da bist du ja, %1$s. %2$s von den neun hast du geschafft. Heute bekäme ich %3$s Plätze voll.");
        text.add(t + "champion", "Champion! %1$s, they paint your face on gingerbread. %3$s people are coming, no matter what you do.", "Champion! %1$s, sie malen dein Gesicht auf Lebkuchen. %3$s Leute kommen, ganz gleich, was du machst.");
        text.add(t + "duel", "Duel: %s", "Zweikampf: %s");
        text.add(t + "duel.any", "Duel", "Zweikampf");
        text.add(t + "hunt", "Beast hunt (five rounds, friends welcome)", "Bestienhatz (fünf Runden, auch mit Freunden)");
        text.add(t + "joust", "Fight in the tournament", "Im Turnier antreten");
        text.add(t + "tourney", "Watch a tournament and bet", "Beim Turnier zusehen und wetten");
        text.add(t + "rules", "How does this work?", "Wie geht das hier?");
        text.add(t + "back", "Back", "Zurück");
        text.add(t + "rules.text",
                "Nobody dies in here. Anyone who falls is spared. Win the crowd: switch between your weapons, dodge, raise your shield at the last moment. Running away bores them. When the laurel branch is golden, flowers, bread and coins rain down. Every fighter has one trick, and there is a remedy for each. There is prize money six times a day.",
                "Hier stirbt keiner. Wer fällt, dem schenkt die Menge das Leben. Gewinn die Leute für dich: Wechsle die Waffen, weich aus, heb den Schild im letzten Augenblick. Weglaufen langweilt sie. Ist der Lorbeerzweig ganz golden, regnet es Blumen, Brot und Münzen. Jeder Kämpfer hat eine besondere Kunst, und gegen jede hilft etwas. Preisgeld gibt es sechsmal am Tag.");
        text.add(t + "against", "Against %s", "%s");
        text.add(t + "against.new", "Against %s (new)", "%s (neu)");
        text.add(t + "running", "Shh. They are fighting. Find yourself a seat.", "Pst. Es wird gekämpft. Such dir einen Platz.");
        text.add(t + "yours", "They are waiting for you in there, not for me.", "Da drinnen warten sie auf dich, nicht auf mich.");
        text.add(t + "quit", "I give up", "Ich gebe auf");
        text.add(t + "bets", "Semi-final: %s against %s. Your bet?", "Halbfinale: %s und %s. Auf wen setzt du?");        // (mehr als zwei Zeilen passen nicht über sechs Antworten)
        text.add(t + "bets.final", "Final: %s against %s. Your bet?", "Finale: %s und %s. Auf wen setzt du?");
        text.add(t + "bet", "%s (pays %s)", "%s (bringt %s)");
        text.add(t + "bet.placed", "Written down: %s on %s. If you are right, you get %s. Take a seat!", "Ist notiert, %1$s. Gewinnt %2$s, bekommst du %3$s. Setz dich!");
    }

    /** Ein Kämpfer: wie er heißt, was man ruft, wenn er hereinkommt, was der Arenameister über ihn erzählt, was gegen seine Kunst hilft, und was die Erzählung zu ihm schreibt. */
    private static void fighter(WarLang.Text text, String id, String en, String de, String callEn, String callDe, String aboutEn, String aboutDe, String hintEn, String hintDe, String storyEn, String storyDe) {
        text.add("boss.kingdomsatwar.arena_" + id, en, de);
        text.add(G + "fighter." + id, callEn, callDe);
        text.add(G + "talk.about." + id, aboutEn, aboutDe);
        text.add(G + "talk.hint." + id, hintEn, hintDe);
        text.add("story.kingdomsatwar.narration.boss_arena_" + id, storyEn, storyDe);
    }
}
