package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Jahrmarkt (seit 2.0). */
final class MarketLang {
    private MarketLang() {}

    private static void fair(WarLang.Text text, String key, String english, String deutsch) {
        text.add("fair.kingdomsatwar." + key, english, deutsch);
    }

    private static void says(WarLang.Text text, String key, String english, String deutsch) {
        fair(text, key, "%s: “" + english + "”", "%s: „" + deutsch + "“");
    }

    private static void trade(WarLang.Text text, String key, String english, String er, String sie) {
        text.add("court.kingdomsatwar.trade." + key, english, er);
        text.add("court.kingdomsatwar.trade." + key + ".female", english, sie);
    }

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.market", "Fairground", "Marktplatz");
        text.add("entity.kingdomsatwar.market_keeper", "Stallholder", "Budenhändler");
        text.add("subtitles.kingdomsatwar.fair.market", "A hurdy-gurdy plays", "Eine Drehleier spielt");

        text.add("market.kingdomsatwar.title", "Market Fair", "Jahrmarkt");
        text.add("market.kingdomsatwar.subtitle", "Stalls, jugglers and rare goods", "Buden, Gaukler und seltene Waren");
        text.add("message.kingdomsatwar.market.tomorrow", "Word is going round: tomorrow is the market fair, in the villages and in your own town.", "Es spricht sich herum: Morgen ist Jahrmarkt, in den Dörfern und in deiner Siedlung.");
        text.add("message.kingdomsatwar.market.today", "Today is %s! The stalls are open until nightfall.", "Heute ist %s! Die Buden stehen, bis es dunkel wird.");
        text.add("command.kingdomsatwar.market.today", "Today is the market fair.", "Heute ist Jahrmarkt.");
        text.add("command.kingdomsatwar.market.tomorrow", "The next market fair is tomorrow.", "Der nächste Jahrmarkt ist morgen.");
        text.add("command.kingdomsatwar.market.next", "The next market fair is in %s days.", "Der nächste Jahrmarkt ist in %s Tagen.");
        text.add("command.kingdomsatwar.market.on", "It is market day: the stalls are going up in every village and town.", "Heute ist Jahrmarkt: In den Dörfern und Siedlungen werden die Buden aufgebaut.");
        text.add("command.kingdomsatwar.market.off", "The fair you called is over.", "Der herbeigerufene Jahrmarkt ist vorbei.");

        // Die Buden
        fair(text, "sweets", "Sweet Stall", "Zuckerbäcker");
        fair(text, "spices", "Spice Stall", "Gewürzbude");
        fair(text, "arms", "Arms Stall", "Waffenbude");
        fair(text, "animals", "Animal Stall", "Tierbude");
        fair(text, "cloth", "Cloth Stall", "Tuchbude");
        fair(text, "maps", "Maps and Curiosities", "Karten und Kuriositäten");
        fair(text, "fortune", "Fortune Teller", "Wahrsagerin");
        fair(text, "stage", "Puppet Theatre", "Puppentheater");
        trade(text, "confectioner", "Confectioner", "Zuckerbäcker", "Zuckerbäckerin");
        trade(text, "spice_dealer", "Spice Trader", "Gewürzhändler", "Gewürzhändlerin");
        trade(text, "arms_dealer", "Arms Dealer", "Waffenhändler", "Waffenhändlerin");
        trade(text, "animal_dealer", "Animal Dealer", "Tierhändler", "Tierhändlerin");
        trade(text, "cloth_dealer", "Draper", "Tuchhändler", "Tuchhändlerin");
        trade(text, "map_dealer", "Map Seller", "Kartenhändler", "Kartenhändlerin");
        trade(text, "fortune_teller", "Fortune Teller", "Wahrsager", "Wahrsagerin");
        trade(text, "puppeteer", "Puppeteer", "Puppenspieler", "Puppenspielerin");

        // Was sie einem zurufen
        says(text, "call.sweets.1", "Candied almonds! Still warm!", "Gebrannte Mandeln! Noch warm!");
        says(text, "call.sweets.2", "A gingerbread heart for someone you like?", "Ein Lebkuchenherz für jemanden, den du magst?");
        says(text, "call.spices.1", "From lands you will find on no map. Go on, smell it!", "Aus Ländern, die auf keiner Karte stehen. Riech einmal daran!");
        says(text, "call.spices.2", "Seeds no village garden has ever seen!", "Saatgut, das in keinem Dorfgarten wächst!");
        says(text, "call.arms.1", "Today only: a masterpiece!", "Nur heute: ein Meisterstück!");
        says(text, "call.arms.2", "You won't find a blade like this in a village smithy.", "So eine Klinge hängt in keiner Dorfschmiede.");
        says(text, "call.animals.1", "This one doesn't bite. Mostly.", "Der hier beißt nicht. Meistens.");
        says(text, "call.animals.2", "Take a friend home with you!", "Nimm einen Freund mit nach Hause!");
        says(text, "call.cloth.1", "Cloaks, hoods, cloth in every colour!", "Umhänge, Kapuzen, Tuch in allen Farben!");
        says(text, "call.cloth.2", "That suits you! So does that. That doesn't.", "Das steht dir! Das auch. Das nicht.");
        says(text, "call.maps.1", "Maps to places no one talks about!", "Karten zu Orten, über die keiner spricht!");
        says(text, "call.maps.2", "A ring, hardly worn. Don't ask whose it was.", "Ein Ring, kaum getragen. Frag nicht, von wem.");
        says(text, "call.fortune.1", "I knew you would come.", "Ich wusste, dass du kommst.");
        says(text, "call.fortune.2", "Come closer. The crystal is having a good day.", "Tritt näher. Die Kugel hat heute einen guten Tag.");

        // Was die Besucher sagen
        says(text, "visitor.any", "What a crowd! Wonderful.", "So ein Gedränge! Herrlich.");
        says(text, "visitor.sweets", "My third heart today. Don't tell anyone.", "Mein drittes Herz heute. Erzähl es keinem.");
        says(text, "visitor.spices", "That one made me sneeze. I'll take two.", "Davon musste ich niesen. Ich nehme zwei.");
        says(text, "visitor.arms", "I'm only looking.", "Ich schaue ja nur.");
        says(text, "visitor.animals", "That parrot insulted me. I want it.", "Der Papagei hat mich beleidigt. Ich will ihn haben.");
        says(text, "visitor.cloth", "Does red suit me?", "Steht mir Rot?");
        says(text, "visitor.maps", "And where is my house on this?", "Und wo ist da mein Haus?");
        says(text, "visitor.fortune", "She says I will spend money soon. Uncanny.", "Sie sagt, dass ich bald Geld ausgebe. Unheimlich.");
        says(text, "visitor.stage", "Hush, here comes the bit with the dragon!", "Pst, gleich kommt die Stelle mit dem Drachen!");
        fair(text, "artist.coin", "%s holds out a hat – a bronze coin would do", "%s hält dir den Hut hin. Eine Bronzemünze genügt.");
        fair(text, "artist.thanks", "%s bows: this one is for you!", "%s verneigt sich: Das hier ist für dich!");

        // Das Puppentheater
        fair(text, "stage.hush", "Shh! The play has started.", "Pst! Das Stück läuft schon.");
        fair(text, "stage.coin", "Put a bronze coin in the hat and the curtain goes up.", "Wirf eine Bronzemünze in den Hut, dann geht der Vorhang auf.");
        fair(text, "play.1", "Once there was a knight who wanted to find a dragon, whatever the cost.", "Es war einmal ein Ritter, der wollte unbedingt einen Drachen finden.");
        fair(text, "play.2", "He looked in the east. He looked in the west.", "Er suchte im Osten. Er suchte im Westen.");
        fair(text, "play.3", "Behind you! Behind you!", "Hinter dir! Hinter dir!");
        fair(text, "play.4", "“Where? I see no dragon.”", "„Wo denn? Ich sehe keinen Drachen.“");
        fair(text, "play.5", "BEHIND YOU!", "HINTER DIR!");
        fair(text, "play.6", "Then they both got a fright. One more than the other.", "Da erschraken sie beide. Einer mehr als der andere.");
        fair(text, "play.7", "And off it went: whack, whack, whack!", "Und dann ging es los: klatsch, klatsch, klatsch!");
        fair(text, "play.8", "The dragon went down like a sack of flour.", "Der Drache fiel um wie ein Sack Mehl.");
        fair(text, "play.9", "The knight felt sorry. He gave him some gingerbread, and they have been dancing ever since.", "Das tat dem Ritter leid. Er gab ihm Lebkuchen, und seitdem tanzen sie zusammen.");
        fair(text, "play.10", "The end! A coin in the hat, if you please.", "Ende! Wer mag, wirft eine Münze in den Hut.");

        // Waffen
        String[][] names = {{"Afterglow", "Abendrot"}, {"North Wind", "Nordwind"}, {"Kingmaker", "Königsmacher"}, {"Last Reminder", "Letzte Mahnung"}, {"Stormtooth", "Sturmzahn"}, {"Kingfisher", "Eisvogel"},
                {"Master Anselm's Pride", "Meister Anselms Stolz"}, {"Widow's Thanks", "Dank der Witwe"}};
        for (int i = 0; i < names.length; i++) {
            fair(text, "masterpiece." + (i + 1), names[i][0], names[i][1]);
        }

        // Tiere
        fair(text, "pet.dog", "Dog", "Hund");
        fair(text, "pet.cat", "Cat", "Katze");
        fair(text, "pet.parrot", "Parrot", "Papagei");
        fair(text, "pet.donkey", "Donkey", "Esel");
        fair(text, "pet.horse", "Saddled Horse", "Gesatteltes Pferd");
        fair(text, "pet.bloodhound", "Bloodhound", "Bluthund");
        fair(text, "pet.pigeon", "Carrier Pigeon", "Brieftaube");
        fair(text, "pet.truffle_pig", "Truffle Pig", "Trüffelschwein");
        fair(text, "pet.hint", "Tame – and yours from the very first moment", "Zahm – und vom ersten Augenblick an deins");
        fair(text, "pet.bought", "%s now belongs to you. Look after each other!", "%s gehört jetzt zu dir. Passt aufeinander auf!");

        // Die Wahrsagerin
        fair(text, "oracle.welcome.1", "Sit down, %s. The crystal has told me about you. What do you want to know?", "Setz dich, %s. Die Kugel hat mir schon von dir erzählt. Was willst du wissen?");
        fair(text, "oracle.welcome.2", "Ah, %s. I expected you earlier. Or later. Ask.", "Ah, %s. Ich habe dich früher erwartet. Oder später. Frag.");
        fair(text, "oracle.welcome.3", "Three things I see today: where something lies, what is coming, and who speaks of you. Where shall we begin, %s?", "Drei Dinge sehe ich heute: wo etwas liegt, was kommt und wer über dich redet. Womit fangen wir an, %s?");
        fair(text, "oracle.title", "The Crystal Ball", "Die Kristallkugel");
        fair(text, "oracle.ask.0", "Draw a card for me", "Leg mir die Karten");
        fair(text, "oracle.ask.1", "Show me a place where something waits", "Zeig mir einen Ort, an dem etwas wartet");
        fair(text, "oracle.ask.2", "What will the next days bring?", "Was bringen die nächsten Tage?");
        fair(text, "oracle.ask.3", "Does anyone wish me ill?", "Will mir jemand Böses?");
        fair(text, "oracle.fog", "Fog. Nothing but fog. I take no money for that. Ask me something else.", "Nebel. Nichts als Nebel. Dafür nehme ich kein Geld. Frag mich etwas anderes.");
        fair(text, "oracle.said", "%1$s: %2$s", "%1$s: %2$s");
        fair(text, "oracle.far.1", "I see it quite clearly: %1$s. To the %2$s, about %3$s blocks from here. Something is waiting for you there.", "Ich sehe es ganz deutlich: %1$s. Im %2$s, etwa %3$s Blöcke von hier. Dort wartet etwas auf dich.");
        fair(text, "oracle.far.2", "Dust. Silence. And then … %1$s. Go %2$s, some %3$s blocks.", "Staub. Stille. Und dann … %1$s. Geh nach %2$s, ungefähr %3$s Blöcke.");
        fair(text, "oracle.far.3", "No one has been there for a long time: %1$s, about %3$s blocks to the %2$s. Take a light with you.", "Da war lange niemand: %1$s, etwa %3$s Blöcke im %2$s. Nimm ein Licht mit.");
        fair(text, "oracle.far.4", "The crystal flickers … %1$s! To the %2$s, %3$s blocks or so. I would not go alone.", "Die Kugel flackert … %1$s! Im %2$s, so an die %3$s Blöcke. Allein ginge ich da nicht hin.");
        fair(text, "oracle.tomorrow", "Tomorrow", "Morgen");
        fair(text, "oracle.in_days", "In %s days", "In %s Tagen");
        fair(text, "oracle.future", "The stars are talkative today.", "Die Sterne sind heute gesprächig.");
        fair(text, "oracle.future.blood_moon", "%s the moon turns red. Bar your doors.", "%s färbt sich der Mond rot. Verriegle die Türen.");
        fair(text, "oracle.future.eclipse", "%s the sun goes dark at noon.", "%s wird es am hellen Tag finster.");
        fair(text, "oracle.future.meteors", "%s stars will fall. Look for what is left of them.", "%s fallen Sterne. Such, was von ihnen übrig bleibt.");
        fair(text, "oracle.future.festival", "%1$s the villages celebrate: %2$s.", "%1$s feiern die Dörfer: %2$s.");
        fair(text, "oracle.future.contest", "%s the anglers meet for their contest.", "%s treffen sich die Angler zum Wettbewerb.");
        fair(text, "oracle.future.market", "%s we shall meet again, at the next fair.", "%s sehen wir uns wieder, auf dem nächsten Jahrmarkt.");
        fair(text, "oracle.future.none", "Quiet days. You should be glad of them.", "Ruhige Tage. Sei froh darüber.");
        fair(text, "oracle.hearts.none", "I see many faces, and none that wishes you ill. Not yet.", "Ich sehe viele Gesichter und keines, das dir Böses will. Noch nicht.");
        fair(text, "oracle.hearts.known", "You know as much as I do already. Speak the name aloud, before it is too late.", "Du weißt längst so viel wie ich. Sprich den Namen aus, bevor es zu spät ist.");
        fair(text, "oracle.hearts.plot", "Whispering, at night, close to you. I hear this much: %s", "Ein Tuscheln, nachts, ganz in deiner Nähe. So viel höre ich: %s");
        text.add("plot.kingdomsatwar.clue.oracle", "The fortune teller has seen something in her crystal:", "Die Wahrsagerin hat etwas in ihrer Kugel gesehen:");
    }
}
