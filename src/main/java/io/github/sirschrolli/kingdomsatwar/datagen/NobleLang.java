package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Adelshäusern, Verschwörungen und Attentätern (seit 2.0). */
final class NobleLang {
    private NobleLang() {}

    /** Eine Forderung und die Antworten: je vier Texte (Antwort und was daraus wird, englisch und deutsch). */
    private static void demand(WarLang.Text text, String id, String english, String deutsch, String... choices) {
        String plea = "court.kingdomsatwar.plea.noble_" + id;
        text.add(plea, english, deutsch);
        for (int i = 0; i + 3 < choices.length; i += 4) {
            String key = plea + "." + (i / 4 + 1);
            text.add(key, choices[i], choices[i + 1]);
            text.add(key + ".then", choices[i + 2], choices[i + 3]);
        }
    }

    static void register(WarLang.Text text) {
        houses(text);
        demands(text);
        plots(text);
        windows(text);
    }

    private static void houses(WarLang.Text text) {
        String[][] houses = {{"falkenstein", "Falkenstein"}, {"silberlinde", "Silberlinde"}, {"wolfsgrund", "Wolfsgrund"}, {"hohenwart", "Hohenwart"}, {"sturmau", "Sturmau"}, {"dornegg", "Dornegg"},
                {"eichenbruch", "Eichenbruch"}, {"nebelhain", "Nebelhain"}, {"goldbach", "Goldbach"}, {"schwanau", "Schwanau"}};
        for (String[] house : houses) {
            text.add("noble.kingdomsatwar.house." + house[0], house[1], house[1]);
        }
        text.add("noble.kingdomsatwar.full", "House %s", "Haus %s");
        text.add("noble.kingdomsatwar.head", "Lord %1$s of %2$s", "Herr %1$s von %2$s");
        text.add("noble.kingdomsatwar.head.female", "Lady %1$s of %2$s", "Frau %1$s von %2$s");
        text.add("noble.kingdomsatwar.man", "%1$s of %2$s", "%1$s von %2$s");
        text.add("noble.kingdomsatwar.gift.war", "Trains your army", "Übt mit deinem Heer");
        text.add("noble.kingdomsatwar.gift.trade", "Sends money every day", "Schickt jeden Tag Geld");
        text.add("noble.kingdomsatwar.gift.hunt", "Sends game every day", "Schickt jeden Tag Wild");
        text.add("noble.kingdomsatwar.gift.craft", "Sends wood and stone", "Schickt Holz und Stein");
        text.add("noble.kingdomsatwar.gift.lore", "Sends experience", "Schickt Erfahrung");
        text.add("noble.kingdomsatwar.sworn", "House %1$s has sworn you loyalty. %2$s soldiers join your army. (%3$s)", "Haus %1$s hat dir Treue geschworen. %2$s Soldaten schließen sich deinem Heer an. (%3$s)");
        text.add("noble.kingdomsatwar.tribute", "Your noble houses have sent something: %s.", "Deine Adelshäuser haben etwas geschickt: %s.");
        text.add("noble.kingdomsatwar.replacement", "House %s sends you a new soldier for one who fell.", "Haus %s schickt dir einen neuen Soldaten für einen Gefallenen.");
        text.add("noble.kingdomsatwar.leaves", "House %s renounces its oath and leaves with all its people!", "Haus %s kündigt dir den Eid und zieht mit all seinen Leuten ab!");
        text.add("noble.kingdomsatwar.no_war", "House %s has waited for your war in vain.", "Haus %s hat vergeblich auf deinen Krieg gewartet.");
        text.add("noble.kingdomsatwar.none", "No noble house serves you yet. Hold court, then someone will come.", "Noch dient dir kein Adelshaus. Halte Audienz, dann meldet sich jemand.");
    }

    private static void demands(WarLang.Text text) {
        demand(text, "oath", "“House %1$s offers you its hand. We bring %2$s soldiers and our best intentions. The soldiers are more reliable.”",
                "„Haus %1$s reicht Euch die Hand. Wir bringen %2$s Soldaten und die besten Absichten. Auf die Soldaten ist Verlass.“",
                "I accept your oath.", "Ich nehme euren Eid an.",
                "A knee on the cold floor, a hand on yours. From today on you have allies with their own opinions.", "Ein Knie auf dem kalten Boden, eine Hand in deiner. Ab heute hast du Verbündete mit eigener Meinung.",
                "Not today.", "Heute nicht.",
                "“As you wish”, and a glance at your curtains that says everything.", "„Wie Ihr wünscht“, und ein Blick auf deine Vorhänge, der alles sagt.");
        demand(text, "feast", "“There is a wedding in our house. A feast in your hall would be the least you could do.”",
                "„In unserem Haus wird geheiratet. Ein Fest in Eurer Halle wäre das Mindeste.“",
                "A feast worthy of you.", "Ein Fest, das euch würdig ist.",
                "They eat, they dance, and someone falls asleep in the soup. A complete success.", "Es wird gegessen und getanzt, und jemand schläft in der Suppe ein. Ein voller Erfolg.",
                "A small one will do.", "Ein kleines muss reichen.",
                "There is only one kind of cake. It gets mentioned several times.", "Es gibt nur eine Sorte Kuchen. Das wird mehrmals erwähnt.",
                "Celebrate at home.", "Feiert doch zu Hause.",
                "They do. You hear the music all the way to your window, and nobody has invited you.", "Das tun sie. Die Musik hört man bis an dein Fenster, und eingeladen hat dich niemand.");
        demand(text, "office", "“Our youngest should become marshal. He can almost ride already.”",
                "„Unser Jüngster soll Marschall werden. Er kann schon fast reiten.“",
                "He shall have the office.", "Er bekommt das Amt.",
                "He gets a hat with feathers. The other houses get very quiet.", "Er bekommt einen Hut mit Federn. Die anderen Häuser werden sehr still.",
                "First he learns to ride.", "Erst lernt er reiten.",
                "He practises diligently. The horse is patient.", "Er übt fleißig. Das Pferd hat Geduld.",
                "Certainly not.", "Auf keinen Fall.",
                "“That will have consequences”, mutters someone with a very large collar.", "„Das wird Folgen haben“, murmelt jemand mit einem sehr großen Kragen.");
        demand(text, "crest", "“House %2$s has hung our coat of arms upside down. On purpose!”",
                "„Haus %2$s hat unser Wappen verkehrt herum aufgehängt. Mit Absicht!“",
                "They shall apologise.", "Sie sollen sich entschuldigen.",
                "They apologise. So politely that it is an insult again.", "Sie entschuldigen sich. So höflich, dass es schon wieder eine Beleidigung ist.",
                "Then hang theirs upside down too.", "Dann hängt ihres auch verkehrt herum.",
                "Now both hang upside down. The people find it an improvement.", "Jetzt hängen beide verkehrt herum. Das Volk findet es schöner so.",
                "You are behaving like children.", "Ihr benehmt euch wie Kinder.",
                "The children in the hall look offended.", "Die Kinder im Saal schauen beleidigt.");
        demand(text, "roof", "“Our castle roof leaks. Help us out, and we'll say no more about it.”",
                "„Das Dach unserer Burg ist undicht. Helft uns aus, dann reden wir nicht mehr darüber.“",
                "Have it repaired properly.", "Lasst es richtig reparieren.",
                "The roof is tight. They invite you to come and look at it. Twice.", "Das Dach ist dicht. Sie laden dich ein, es dir anzusehen. Zweimal.",
                "I'll pay a third.", "Ich zahle ein Drittel.",
                "Now a third of the roof is tight.", "Jetzt ist ein Drittel vom Dach dicht.",
                "Put buckets under it.", "Stellt Eimer darunter.",
                "“We have run out of buckets.”", "„Die Eimer sind uns schon ausgegangen.“");
        demand(text, "seat", "“At table we sit next to the kitchen! House %2$s sits next to you.”",
                "„Bei Tisch sitzen wir neben der Küche! Haus %2$s sitzt neben Euch.“",
                "From today you sit beside me.", "Ab heute sitzt ihr neben mir.",
                "House %2$s now sits next to the kitchen and can smell what you will eat.", "Haus %2$s sitzt jetzt neben der Küche und riecht, was es bei dir gibt.",
                "Move closer, there's room for all.", "Rückt zusammen, es ist Platz für alle.",
                "It is cramped. But nobody is sitting next to the kitchen any more.", "Es ist eng. Aber neben der Küche sitzt niemand mehr.",
                "It's warm by the kitchen.", "Neben der Küche ist es warm.",
                "The cook feels flattered. He is the only one.", "Der Koch fühlt sich geschmeichelt. Er ist der Einzige.");
        demand(text, "portrait", "“A portrait of our great-grandfather belongs in your hall. It is only four paces wide.”",
                "„Ein Bild unseres Urgroßvaters gehört in Eure Halle. Es ist nur vier Schritte breit.“",
                "Hang it up.", "Hängt es auf.",
                "He squints. You get used to it.", "Er schielt. Man gewöhnt sich daran.",
                "Above my throne!", "Direkt über meinen Thron!",
                "Now he looks over your shoulder during every audience. The other houses are measuring their own paintings.", "Jetzt schaut er dir bei jeder Audienz über die Schulter. Die anderen Häuser messen schon ihre eigenen Bilder aus.",
                "We still have room in the cellar.", "Im Keller ist noch Platz.",
                "Great-grandfather is now guarding the turnips.", "Urgroßvater bewacht jetzt die Rüben.");
        demand(text, "war", "“Our people are getting rusty. Lead them into battle, before they start knitting!”",
                "„Unsere Leute rosten ein. Führt sie in eine Schlacht, ehe sie mit dem Stricken anfangen!“",
                "Soon. You have my word.", "Bald. Ihr habt mein Wort.",
                "They want to see a victory within six days. The swords are already being sharpened.", "Sechs Tage lang warten sie auf einen Sieg. Die Schwerter werden schon geschliffen.",
                "Then they shall drill.", "Dann sollen sie üben.",
                "They march in circles until the grass gives up. Your army learns a lot.", "Sie marschieren im Kreis, bis das Gras aufgibt. Dein Heer lernt viel dabei.",
                "I don't wage war out of boredom.", "Ich führe keinen Krieg aus Langeweile.",
                "In the evening you hear the clicking of knitting needles.", "Abends hört man Stricknadeln klappern.");
        demand(text, "hunt", "“We are going hunting and would like you to come along. Last year only one of us fell into the pond.”",
                "„Wir gehen auf die Jagd und hätten Euch gern dabei. Letztes Jahr ist nur einer von uns in den Teich gefallen.“",
                "I'll come along.", "Ich komme mit.",
                "You bring home plenty of meat. This year two fell into the pond.", "Ihr bringt reichlich Fleisch nach Hause. Dieses Jahr sind zwei in den Teich gefallen.",
                "I have no time.", "Dafür habe ich keine Zeit.",
                "“A pity”, and the dogs look disappointed too.", "„Schade“, und die Hunde schauen auch ganz enttäuscht.");
        demand(text, "tax", "“We don't pay taxes. We are nobility, after all.”",
                "„Steuern zahlen wir keine. Wir sind schließlich Adel.“",
                "Agreed.", "Einverstanden.",
                "Word spreads quickly. At the market people now ask how one becomes nobility.", "Das spricht sich herum. Auf dem Markt fragen die Leute jetzt, wie man Adel wird.",
                "You pay half.", "Ihr zahlt die Hälfte.",
                "They pay half. In very small coins.", "Sie zahlen die Hälfte. In sehr kleinen Münzen.",
                "Everyone pays.", "Hier zahlen alle.",
                "The people cheer. Someone with a fur collar doesn't.", "Das Volk jubelt. Jemand mit Pelzkragen nicht.");
        demand(text, "hat", "“House %2$s laughed at my hat! I demand satisfaction!”",
                "„Haus %2$s hat über meinen Hut gelacht! Ich verlange Genugtuung!“",
                "A duel. With wooden swords.", "Ein Duell. Mit Holzschwertern.",
                "After an hour both are out of breath and friends. The hat won.", "Nach einer Stunde sind beide außer Atem und befreundet. Gewonnen hat der Hut.",
                "The hat is a bit ridiculous.", "Der Hut ist ein bisschen albern.",
                "House %2$s laughs again. This time the whole hall joins in.", "Haus %2$s lacht wieder. Diesmal lacht der ganze Saal mit.",
                "Laughing is forbidden from now on.", "Lachen ist ab sofort verboten.",
                "It gets a very quiet week.", "Es wird eine sehr stille Woche.");
    }

    private static void plots(WarLang.Text text) {
        text.add("plot.kingdomsatwar.letter", "✉ A letter without a name was slipped under your door: “Someone at your court wants to overthrow you.”", "✉ Unter deiner Tür liegt ein Brief ohne Namen: „Jemand an deinem Hof will dich stürzen.“");
        text.add("plot.kingdomsatwar.read", "[Look into it]", "[Nachforschen]");
        text.add("plot.kingdomsatwar.read.tip", "Or type /kaw adel", "Oder gib /kaw adel ein");
        text.add("plot.kingdomsatwar.witness", "Someone in %s has seen something and wants to talk to you. Look for the glow above their head.", "Jemand in %s hat etwas gesehen und will mit dir reden. Achte auf das Leuchten über dem Kopf.");
        text.add("plot.kingdomsatwar.whisper", "You hear voices in the dark, somewhere to the %s. Sneak up and listen.", "Du hörst Stimmen im Dunkeln, irgendwo im %s. Schleich dich an und hör zu.");
        text.add("plot.kingdomsatwar.listening", "You are listening … %s", "Du lauschst … %s");
        text.add("plot.kingdomsatwar.spotted", "They have noticed you and are gone. Perhaps they will meet again tomorrow night.", "Sie haben dich bemerkt und sind fort. Vielleicht treffen sie sich morgen Nacht wieder.");
        text.add("plot.kingdomsatwar.clue.witness", "%s whispers something to you:", "%s flüstert dir etwas zu:");
        text.add("plot.kingdomsatwar.clue.meeting", "You have heard enough:", "Du hast genug gehört:");
        text.add("plot.kingdomsatwar.clue.body", "You find a note on one of the assassins:", "Bei einem der Attentäter findest du einen Zettel:");
        text.add("plot.kingdomsatwar.enough", "That is enough to know who it is. Sit down on your throne and accuse the traitor.", "Das reicht, um zu wissen, wer es ist. Setz dich auf deinen Thron und klag den Verräter an.");
        text.add("plot.kingdomsatwar.hint.hand.0", "The traitor writes with the left hand.", "Der Verräter schreibt mit der linken Hand.");
        text.add("plot.kingdomsatwar.hint.hand.1", "The traitor writes with the right hand.", "Der Verräter schreibt mit der rechten Hand.");
        text.add("plot.kingdomsatwar.hint.hand.2", "The traitor never takes off the gloves.", "Der Verräter zieht nie die Handschuhe aus.");
        text.add("plot.kingdomsatwar.hint.scent.0", "The traitor smells of horses.", "Der Verräter riecht nach Pferd.");
        text.add("plot.kingdomsatwar.hint.scent.1", "The traitor smells of ink.", "Der Verräter riecht nach Tinte.");
        text.add("plot.kingdomsatwar.hint.scent.2", "The traitor smells of roses.", "Der Verräter riecht nach Rosen.");
        text.add("plot.kingdomsatwar.hint.wax.0", "The traitor seals letters with red wax.", "Der Verräter siegelt mit rotem Wachs.");
        text.add("plot.kingdomsatwar.hint.wax.1", "The traitor seals letters with blue wax.", "Der Verräter siegelt mit blauem Wachs.");
        text.add("plot.kingdomsatwar.hint.wax.2", "The traitor seals letters with green wax.", "Der Verräter siegelt mit grünem Wachs.");
        text.add("plot.kingdomsatwar.mark.hand.0", "Writes left-handed", "Schreibt mit links");
        text.add("plot.kingdomsatwar.mark.hand.1", "Writes right-handed", "Schreibt mit rechts");
        text.add("plot.kingdomsatwar.mark.hand.2", "Always wears gloves", "Trägt Handschuhe");
        text.add("plot.kingdomsatwar.mark.scent.0", "Smells of horses", "Riecht nach Pferd");
        text.add("plot.kingdomsatwar.mark.scent.1", "Smells of ink", "Riecht nach Tinte");
        text.add("plot.kingdomsatwar.mark.scent.2", "Smells of roses", "Riecht nach Rosen");
        text.add("plot.kingdomsatwar.mark.wax.0", "Seals with red wax", "Siegelt rot");
        text.add("plot.kingdomsatwar.mark.wax.1", "Seals with blue wax", "Siegelt blau");
        text.add("plot.kingdomsatwar.mark.wax.2", "Seals with green wax", "Siegelt grün");
        String[][] offices = {{"steward", "Treasurer", "Kämmerer", "Kämmerin"}, {"cupbearer", "Cupbearer", "Mundschenk", "Mundschenkin"}, {"cook", "Court cook", "Hofkoch", "Hofköchin"},
                {"captain", "Captain of the guard", "Hauptmann der Wache", "Hauptfrau der Wache"}, {"physician", "Court physician", "Leibarzt", "Leibärztin"}};
        for (String[] office : offices) {
            text.add("plot.kingdomsatwar.office." + office[0], office[1], office[2]);
            text.add("plot.kingdomsatwar.office." + office[0] + ".female", office[1], office[3]);
        }
        text.add("plot.kingdomsatwar.office.house", "House %s", "Haus %s");
        text.add("plot.kingdomsatwar.assassin", "Assassin", "Attentäter");
        text.add("plot.kingdomsatwar.alarm", "%s raises the alarm: assassins!", "%s schlägt Alarm: Attentäter!");
        text.add("plot.kingdomsatwar.shadow", "A shadow! Someone is right behind you!", "Ein Schatten! Jemand ist dicht hinter dir!");
        text.add("plot.kingdomsatwar.survived", "The assassins are beaten.", "Die Attentäter sind besiegt.");
        text.add("plot.kingdomsatwar.throne", "You can only accuse someone from your throne.", "Anklagen kannst du nur von deinem Thron aus.");
        text.add("plot.kingdomsatwar.right", "%1$s (%2$s) turns pale and confesses everything. The traitor is found!", "%1$s (%2$s) wird blass und gesteht alles. Der Verräter ist gefunden!");
        text.add("plot.kingdomsatwar.right.house", "%1$s (%2$s) turns pale and confesses everything. %3$s takes over and swears you loyalty anew.", "%1$s (%2$s) wird blass und gesteht alles. %3$s übernimmt und schwört dir neu die Treue.");
        text.add("plot.kingdomsatwar.reward", "In the traitor's chest you find %s.", "In der Truhe des Verräters findest du %s.");
        text.add("plot.kingdomsatwar.wrong", "%1$s (%2$s) was innocent! The whole hall falls silent.", "%1$s (%2$s) war unschuldig! Der ganze Saal wird still.");
        text.add("plot.kingdomsatwar.command.failed", "That needs a settlement and, for a meeting or an attack, a plot (/kaw adel verschwoerung).", "Dafür brauchst du eine Siedlung und für Treffen oder Attentat eine Verschwörung (/kaw adel verschwoerung).");
        text.add("plot.kingdomsatwar.wrong.hint", "The traitor is warned now. Don't be without soldiers tonight.", "Der Verräter ist jetzt gewarnt. Sei heute Nacht nicht ohne Soldaten.");
    }

    private static void windows(WarLang.Text text) {
        text.add("gui.kingdomsatwar.court.loyalty", "Loyalty %s", "Treue %s");
        text.add("gui.kingdomsatwar.nobles.title", "Your Noble Houses", "Deine Adelshäuser");
        text.add("gui.kingdomsatwar.nobles.count", "%1$s of %2$s", "%1$s von %2$s");
        text.add("gui.kingdomsatwar.nobles.room", "There is still room at your court. Sit on your throne in daylight, then a house will offer you its oath.",
                "An deinem Hof ist noch Platz. Setz dich bei Tag auf deinen Thron, dann bietet dir bald ein Haus seinen Eid an.");
        text.add("gui.kingdomsatwar.nobles.no_town", "Found a settlement first. Noble houses only serve someone who has land.", "Gründe erst eine Siedlung. Adelshäuser dienen nur jemandem, der Land hat.");
        text.add("gui.kingdomsatwar.nobles.man", "%s soldier", "%s Soldat");
        text.add("gui.kingdomsatwar.nobles.men", "%s soldiers", "%s Soldaten");
        text.add("gui.kingdomsatwar.nobles.now", "Wants to see you!", "Will dich sprechen!");
        text.add("gui.kingdomsatwar.nobles.tomorrow", "Back tomorrow", "Kommt morgen wieder");
        text.add("gui.kingdomsatwar.nobles.later", "Back in %s days", "Kommt in %s Tagen wieder");
        text.add("gui.kingdomsatwar.nobles.war", "Waits for a victory: %s days left", "Wartet auf einen Sieg: noch %s Tage");
        text.add("gui.kingdomsatwar.nobles.loyal.0", "Whispers in corners", "Tuschelt in den Ecken");
        text.add("gui.kingdomsatwar.nobles.loyal.1", "Is offended", "Ist beleidigt");
        text.add("gui.kingdomsatwar.nobles.loyal.2", "Is waiting and seeing", "Wartet ab");
        text.add("gui.kingdomsatwar.nobles.loyal.3", "Stands by you", "Steht zu dir");
        text.add("gui.kingdomsatwar.nobles.loyal.4", "Would go through fire for you", "Ginge für dich durchs Feuer");
        text.add("gui.kingdomsatwar.nobles.houses", "To the houses", "Zu den Häusern");
        text.add("gui.kingdomsatwar.nobles.plot", "Who is the traitor?", "Wer ist der Verräter?");
        text.add("gui.kingdomsatwar.nobles.who", "Who is the traitor?", "Wer ist der Verräter?");
        text.add("gui.kingdomsatwar.nobles.accuse", "Accuse", "Anklagen");
        text.add("gui.kingdomsatwar.nobles.sure", "Quite sure?", "Ganz sicher?");
        text.add("gui.kingdomsatwar.nobles.innocent", "Was innocent", "War unschuldig");
        text.add("gui.kingdomsatwar.nobles.accuse.tip", "Only from your throne. If you accuse the wrong one, the traitor strikes tonight.", "Nur auf deinem Thron. Triffst du den Falschen, schlägt der Verräter noch heute Nacht zu.");
        text.add("gui.kingdomsatwar.nobles.missing.0", "The letter tells you something about the handwriting.", "Der Brief verrät etwas über die Handschrift.");
        text.add("gui.kingdomsatwar.nobles.missing.1", "Someone in your settlement has seen something. Look for the glow.", "Jemand in deiner Siedlung hat etwas gesehen. Achte auf das Leuchten.");
        text.add("gui.kingdomsatwar.nobles.missing.2", "At night they meet near your settlement. Sneak up on them.", "Nachts treffen sie sich bei deiner Siedlung. Schleich dich an.");
    }
}
