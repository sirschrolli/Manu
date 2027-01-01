package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Hofball und zum Wohlwollen der Reiche (seit 2.0). */
final class BallLang {
    private BallLang() {}

    private static void ball(WarLang.Text text, String key, String english, String deutsch) {
        text.add("ball.kingdomsatwar." + key, english, deutsch);
    }

    /** Was jemand sagt: in Anführungszeichen, davor sein Name. */
    private static void says(WarLang.Text text, String who, String english, String deutsch) {
        ball(text, "line." + who, "%s: “" + english + "”", "%s: „" + deutsch + "“");
    }

    static void register(WarLang.Text text) {
        // ---- Wohlwollen
        text.add("goodwill.kingdomsatwar.angry", "furious", "erbost");
        text.add("goodwill.kingdomsatwar.cool", "cool", "kühl");
        text.add("goodwill.kingdomsatwar.polite", "polite", "höflich");
        text.add("goodwill.kingdomsatwar.friendly", "friendly", "freundlich");
        text.add("goodwill.kingdomsatwar.warm", "warm", "herzlich");
        text.add("goodwill.kingdomsatwar.up", "%1$s thinks better of you now: %2$s.", "%1$s denkt jetzt besser von dir: %2$s.");
        text.add("goodwill.kingdomsatwar.down", "%1$s thinks less of you now: %2$s.", "%1$s denkt jetzt schlechter von dir: %2$s.");
        text.add("goodwill.kingdomsatwar.now", "%1$s: %2$s", "%1$s: %2$s");

        // ---- Einladen
        ball(text, "title", "Ball", "Hofball");
        ball(text, "offer", "Your court asks whether you would like to give a ball tonight.", "Dein Hof fragt, ob du heute Abend einen Ball geben willst.");
        ball(text, "offer.click", "[Invite the guests]", "[Gäste einladen]");
        ball(text, "offer.tooltip", "The rulers of every realm you know and are not at war with", "Die Herrscher aller Reiche, die du kennst und mit denen du nicht im Krieg liegst");
        ball(text, "no.town", "You need a settlement of your own to give a ball.", "Für einen Ball brauchst du eine eigene Siedlung.");
        ball(text, "no.running", "Your hall is already full of guests.", "Dein Saal ist schon voller Gäste.");
        ball(text, "no.throne", "Sit down on your throne first.", "Setz dich zuerst auf deinen Thron.");
        ball(text, "no.expected", "The guests are already invited. They come at sunset.", "Die Gäste sind schon eingeladen. Sie kommen bei Sonnenuntergang.");
        ball(text, "no.wait", "Your guests are still resting their feet. Invite them again in %s days.", "Deine Gäste erholen sich noch vom letzten Ball. Lade sie in %s Tagen wieder ein.");
        ball(text, "no.room", "There is no room to dance here. Keep an open floor of at least 7 × 9 blocks in front of the throne.",
                "Hier kann niemand tanzen. Vor dem Thron muss ein freier Boden sein, mindestens 7 × 9 Blöcke groß.");
        ball(text, "no.late", "It is too late for tonight. Ask again in the morning.", "Für heute ist es zu spät. Frag morgen früh noch einmal.");
        ball(text, "no.coins", "Kitchen and cellar would cost %s. You do not have that much with you.", "Küche und Keller kosten %s. So viel hast du nicht dabei.");
        ball(text, "soon", "The tables are laid for %s. The first guests are already in the courtyard!", "Für %s wird aufgetischt. Die ersten Gäste stehen schon auf dem Hof!");
        ball(text, "tonight", "The messengers ride out, and the tables are laid for %s. Be in your throne room at sunset.",
                "Die Boten reiten los, und für %s wird aufgetischt. Sei bei Sonnenuntergang in deinem Thronsaal.");
        ball(text, "begins", "The ball begins! Receive your guests from the throne or in the hall.", "Der Ball beginnt! Empfang deine Gäste auf dem Thron oder im Saal.");
        ball(text, "waiting", "The sun is setting, and your guests are waiting at the door of your throne room!", "Die Sonne geht unter, und deine Gäste warten vor der Tür deines Thronsaals!");
        ball(text, "missed", "Your guests stood before a locked door. The cooks say the food was excellent.", "Deine Gäste standen vor verschlossener Tür. Das Essen war ausgezeichnet, sagen die Köche.");

        // ---- Der Abend
        ball(text, "consort", "%1$s of %2$s", "%1$s aus %2$s");
        ball(text, "house", "good family", "gutem Hause");
        ball(text, "citizen", "Merchant %s", "Kaufherr %s");
        ball(text, "citizen.female", "Merchant %s", "Kauffrau %s");
        ball(text, "call", "Herald: “%1$s and %2$s!”", "Herold: „%1$s und %2$s!“");
        ball(text, "hint.talk", "Click a guest to talk – or to ask for a dance.", "Klick einen Gast an, um mit ihm zu reden oder ihn zum Tanz zu bitten.");
        ball(text, "hint.dance", "The minstrels tune their instruments. Take your places!", "Die Spielleute stimmen ihre Instrumente. Auf die Plätze!");
        ball(text, "host_gone", "The host is gone. The guests fetch their cloaks.", "Der Gastgeber ist fort. Die Gäste holen ihre Mäntel.");
        ball(text, "dance.join", "You are dancing! Sneak to stop", "Du tanzt! Schleichen: aufhören");
        ball(text, "dance.yes", "With pleasure! As soon as the music plays.", "Mit Vergnügen! Sobald die Musik spielt.");
        ball(text, "dance.taken", "I have already promised this dance to someone else.", "Diesen Tanz habe ich schon jemand anderem versprochen.");
        ball(text, "danced", "%s thanks you for the dance.", "%s bedankt sich für den Tanz.");
        ball(text, "farewell", "It has grown late. The guests say goodbye.", "Es ist spät geworden. Die Gäste verabschieden sich.");
        ball(text, "over.home", "A lovely evening. Your guests will talk about it for a long time.", "Ein schöner Abend. Deine Gäste werden noch lange davon reden.");
        ball(text, "over", "The ball is over. This is what the realms think of you now:", "Der Ball ist aus. So stehen die Reiche jetzt zu dir:");
        ball(text, "over.realm", "%1$s: %2$s (%3$s)", "%1$s: %2$s (%3$s)");
        ball(text, "over.gift", "and leaves you %s", "und lässt dir %s da");

        // ---- Wer nur einen Satz sagt
        says(text, "minstrel", "Any wishes? We know two tunes, and one of them well.", "Wünsche? Wir kennen zwei Stücke, und eins davon gut.");
        says(text, "entry", "What a hall! One moment, we have only just arrived.", "Was für ein Saal! Einen Augenblick, wir sind eben erst angekommen.");
        says(text, "bye", "Thank you for the lovely evening!", "Habt Dank für den schönen Abend!");
        says(text, "dancing", "Later, please – I must not lose count!", "Später, bitte – ich darf mich nicht verzählen!");
        says(text, "drink", "A cup of wine? To your health!", "Ein Becher Wein? Zum Wohl!");
        says(text, "enough", "You have had yours. The others are thirsty too.", "Ihr hattet schon einen. Die anderen haben auch Durst.");
        says(text, "herald", "Only the host tells me when to sound the horn.", "Wann ich ins Horn stoße, sagt mir nur der Gastgeber.");
        ball(text, "line.busy", "%s is busy right now.", "%s hat gerade anderes im Kopf.");

        // ---- Begrüßung
        ball(text, "greet.angry.1", "I came for the food, %s. Not for you.", "Ich bin wegen des Essens hier, %s. Nicht wegen Euch.");
        ball(text, "greet.angry.2", "You have nerve, inviting me after all that.", "Ihr habt Mut, mich nach all dem einzuladen.");
        ball(text, "greet.cool.1", "Good evening. Nice curtains.", "Guten Abend. Hübsche Vorhänge.");
        ball(text, "greet.cool.2", "%s. I had expected a smaller hall.", "%s. Ich hatte einen kleineren Saal erwartet.");
        ball(text, "greet.polite.1", "%s! Thank you for the invitation. I have heard much about you.", "%s! Habt Dank für die Einladung. Ich habe viel von Euch gehört.");
        ball(text, "greet.polite.2", "A fine evening. Is the wine from around here?", "Ein schöner Abend. Ist der Wein von hier?");
        ball(text, "greet.friendly.1", "%s! I saved a place for you at my side.", "%s! Ich habe Euch einen Platz neben mir freigehalten.");
        ball(text, "greet.friendly.2", "One breathes more easily with good neighbours. Good to see you!", "Mit guten Nachbarn lebt es sich leichter. Schön, Euch zu sehen!");
        ball(text, "greet.warm.1", "There you are at last, my friend! Come, tell me everything.", "Da seid Ihr ja endlich! Kommt, erzählt, was gibt es bei Euch?");
        ball(text, "greet.warm.2", "For you, %s, I would have ridden through a blizzard.", "Für Euch, %s, wäre ich auch durch einen Schneesturm geritten.");
        ball(text, "greet.home.1", "A ball at our place! My mother will not believe it.", "Ein Ball bei uns! Das glaubt mir meine Mutter nie.");
        ball(text, "greet.home.2", "I have practised the bow for three days, %s. Was it right?", "Drei Tage habe ich die Verbeugung geübt, %s. War sie richtig?");

        // ---- Wer man ist, und was man fragen kann
        ball(text, "role", "%1$s · %2$s", "%1$s · %2$s");
        ball(text, "role.home", "Guest from your own land", "Gast aus deinem eigenen Land");
        ball(text, "role.herald", "Your herald", "Dein Herold");
        ball(text, "role.cupbearer", "Cupbearer", "Mundschenk");
        ball(text, "ask.praise", "Pay a compliment", "Ein Kompliment machen");
        ball(text, "ask.news", "What is the news?", "Was gibt es Neues?");
        ball(text, "ask.gift", "Hand over a present", "Ein Geschenk überreichen");
        ball(text, "ask.treaty", "Talk about a treaty", "Über einen Vertrag reden");
        ball(text, "ask.dance", "May I have this dance?", "Darf ich bitten?");
        ball(text, "ask.back", "Something else …", "Noch etwas anderes …");

        // ---- Komplimente: die ersten sechs für Stärken, die anderen für das, was einem Reich gerade fehlt
        ball(text, "praise.ask", "(What do you praise about %s?)", "(Was lobst du an %s?)");
        ball(text, "praise.rich", "People talk about your treasury even in my smallest village.", "Von Eurer Schatzkammer erzählt man sich noch in meinem kleinsten Dorf.");
        ball(text, "praise.stalwart", "Your warriors simply do not fall over. How do you do it?", "Eure Krieger fallen einfach nicht um. Wie macht Ihr das?");
        ball(text, "praise.marksmen", "Your archers hit a coin at a hundred paces.", "Eure Schützen treffen eine Münze auf hundert Schritt.");
        ball(text, "praise.cavalry", "There are no horses anywhere like the ones in your stables.", "Solche Pferde wie in Euren Ställen gibt es kein zweites Mal.");
        ball(text, "praise.host", "When your army marches, my cups rattle in the cupboard.", "Wenn Euer Heer marschiert, klirren bei mir die Becher im Schrank.");
        ball(text, "praise.traders", "At your markets you get everything, and at a fair price.", "Auf Euren Märkten bekommt man alles, und zu fairen Preisen.");
        ball(text, "praise.poor", "In your halls even the door handles must be gold.", "Bei Euch sind bestimmt sogar die Türklinken aus Gold.");
        ball(text, "praise.undermanned", "I have never seen as many guards as at your castle.", "So viele Wachen wie auf Eurer Burg habe ich nirgends gesehen.");
        ball(text, "praise.poor_aim", "No sparrow is safe from your archers.", "Vor Euren Schützen ist kein Spatz sicher.");
        ball(text, "praise.slow", "Your messengers are famous for their speed.", "Eure Boten sind für ihre Schnelligkeit berühmt.");
        ball(text, "praise.quarrelsome", "Enviable, how well everyone gets along at your court.", "Beneidenswert, wie gut sich an Eurem Hof alle vertragen.");
        ball(text, "praise.hungry", "Your barns must be full to the roof.", "Eure Scheunen sind sicher voll bis unters Dach.");
        ball(text, "praise.right.1", "Ha! Finally someone who knows what matters. You have done your homework.", "Ha! Endlich jemand, der weiß, worauf es ankommt. Ihr habt Euch vorbereitet.");
        ball(text, "praise.right.2", "You noticed? My people will be proud when I tell them at home.", "Das ist Euch aufgefallen? Da werden meine Leute stolz sein, wenn ich das daheim erzähle.");
        ball(text, "praise.wrong.1", "Is that supposed to be a joke? You know exactly how it is with us.", "Soll das ein Witz sein? Ihr wisst genau, wie es bei uns damit steht.");
        ball(text, "praise.wrong.2", "… I think I shall have another cup of wine. Over there.", "… Ich glaube, ich hole mir noch einen Wein. Dort drüben.");
        ball(text, "praise.other.1", "You must be thinking of someone else. But thank you.", "Da verwechselt Ihr mich wohl mit jemandem. Aber danke.");
        ball(text, "praise.other.2", "Hm. Kind of you to say so.", "Hm. Nett, dass Ihr das sagt.");

        // ---- Geschenk, Vertrag, Neuigkeiten
        ball(text, "gift.rich", "How charming! I have three of those at home, but none from you.", "Wie reizend! Davon habe ich daheim schon drei, aber keins von Euch.");
        ball(text, "gift.poor", "For me? … Give me a moment, please. Nobody has done that in years.", "Für mich? … Gebt mir einen Augenblick, bitte. Das hat seit Jahren niemand getan.");
        ball(text, "gift.thanks", "Oh! You really did not have to. But I am glad you did.", "Oh! Das war doch nicht nötig. Aber es freut mich sehr.");
        ball(text, "treaty.ask", "Business, at a ball? Well then. What do you have in mind?", "Geschäfte, auf einem Ball? Na gut. Woran denkt Ihr?");
        ball(text, "treaty.not", "%1$s (%2$s)", "%1$s (%2$s)");
        ball(text, "said", "%1$s: “%2$s”", "%1$s: „%2$s“");
        ball(text, "news.war", "You did not hear this from me: they are planning a campaign against you. %s", "Das habt Ihr nicht von mir: Man plant einen Feldzug gegen Euch. %s");
        ball(text, "news.feud", "%1$s and %2$s are at each other's throats. %3$s", "%1$s und %2$s gehen sich an die Gurgel. %3$s");
        ball(text, "news.place.1", "My huntsman found something: %1$s, to the %2$s, about %3$s blocks from here. He ran away. You would not.",
                "Mein Jäger hat etwas entdeckt: %1$s, im %2$s, etwa %3$s Blöcke von hier. Er ist weggelaufen. Ihr würdet das nicht tun.");
        ball(text, "news.place.2", "Do you know %1$s? About %3$s blocks to the %2$s. They say nobody has cleared it out yet.",
                "Kennt Ihr %1$s? Etwa %3$s Blöcke im %2$s. Es heißt, da hat noch niemand aufgeräumt.");
        ball(text, "news.place.3", "On the way here we passed %1$s, to the %2$s, about %3$s blocks away. The horses would not go any closer.",
                "Auf dem Weg hierher kamen wir an %1$s vorbei, im %2$s, gut %3$s Blöcke entfernt. Die Pferde wollten nicht näher heran.");
        ball(text, "news.small.1", "My cook wants to marry my stable master. Now there is horse-shaped bread every day.", "Meine Köchin will meinen Stallmeister heiraten. Seitdem gibt es jeden Tag Brot in Pferdeform.");
        ball(text, "news.small.2", "I had my portrait painted. It is so good that I send it to the meetings I do not like.", "Ich habe mich malen lassen. Das Bild ist so gut, dass ich es zu Sitzungen schicke, die mir nicht gefallen.");
        ball(text, "news.small.3", "Someone has stolen all the left shoes from my guards' barracks. Only the left ones!", "Jemand hat in meiner Wachstube alle linken Schuhe gestohlen. Nur die linken!");
        ball(text, "news.small.4", "My dragon keeper has quit. The dragon was sadder about it than I was.", "Mein Drachenpfleger hat gekündigt. Der Drache war trauriger darüber als ich.");
        ball(text, "news.small.5", "We have a ghost in the west tower. It tidies up. Nobody complains.", "Bei uns im Westturm spukt es. Der Geist räumt auf. Es hat sich noch niemand beschwert.");
        ball(text, "news.small.6", "My herald has been hoarse for a week. It has never been so peaceful.", "Mein Herold ist seit einer Woche heiser. So friedlich war es noch nie.");

        // ---- Der Herold
        ball(text, "herald.ask", "What do you wish? The minstrels are waiting for a sign.", "Was wünscht Ihr? Die Spielleute warten auf ein Zeichen.");
        ball(text, "herald.music", "Let them play!", "Sie sollen aufspielen!");
        ball(text, "herald.end", "The evening is over.", "Der Abend ist zu Ende.");
        ball(text, "herald.music.yes", "Take your partners! The next dance begins.", "Sucht Euch einen Partner! Der nächste Tanz beginnt.");
        ball(text, "herald.end.yes", "Very well. I will have the cloaks brought.", "Sehr wohl. Ich lasse die Mäntel bringen.");

        // ---- Der vergiftete Kelch
        ball(text, "cup.offers", "A cupbearer holds out a goblet to you. Click him to answer.", "Ein Mundschenk hält dir einen Kelch hin. Klick ihn an, um zu antworten.");
        ball(text, "cup.whisper", "%s whispers: “I do not know that man …”", "%s flüstert: „Den kenne ich nicht …“");
        ball(text, "cup.ask", "The best wine in the house, %s. Only for you.", "Der beste Wein des Hauses, %s. Nur für Euch.");
        ball(text, "cup.drink", "To your health! (drink)", "Zum Wohl! (trinken)");
        ball(text, "cup.taste", "You first.", "Trink du zuerst.");
        ball(text, "cup.guards", "Guards! Seize him!", "Wachen! Ergreift ihn!");
        ball(text, "cup.no", "Not now, thank you.", "Danke, jetzt nicht.");
        ball(text, "cup.drink.bad", "(He smiles. A little too widely.)", "(Er lächelt. Ein bisschen zu breit.)");
        ball(text, "cup.drink.good", "A good year, isn't it?", "Ein guter Jahrgang, nicht wahr?");
        ball(text, "cup.taste.bad", "I … I am not allowed to drink on duty! (His hand trembles so much that the goblet falls.)", "Ich … ich darf im Dienst nicht trinken! (Seine Hand zittert so, dass der Kelch zu Boden fällt.)");
        ball(text, "cup.taste.good", "With pleasure! (He drinks and smacks his lips.) Excellent. Shall I pour you one too?", "Mit Vergnügen! (Er trinkt und schnalzt mit der Zunge.) Vorzüglich. Soll ich Euch auch einen einschenken?");
        ball(text, "cup.guards.bad", "(He turns as white as chalk and lets the tray drop.)", "(Er wird weiß wie Kreide und lässt das Tablett fallen.)");
        ball(text, "cup.guards.good", "But … it is only wine! I have been working here since spring!", "Aber … das ist doch nur Wein! Ich arbeite seit dem Frühjahr hier!");
        ball(text, "cup.no.answer", "As you wish. Then someone else will be glad of it.", "Wie Ihr wünscht. Dann freut sich jemand anderes.");
        ball(text, "cup.drunk", "The wine burns like fire! The cupbearer runs for the door.", "Der Wein brennt wie Feuer! Der Mundschenk rennt zur Tür.");
        ball(text, "cup.good", "A good drop. You feel warm inside.", "Ein guter Tropfen. Dir wird ganz warm.");
        ball(text, "cup.guest", "%s drinks – and sinks to the floor! The cupbearer runs for the door.", "%s trinkt – und sinkt zu Boden! Der Mundschenk rennt zur Tür.");
        ball(text, "cup.guest.good", "%s drinks and raises the goblet to you.", "%s trinkt und hebt den Kelch auf dein Wohl.");
        ball(text, "cup.confess", "The false cupbearer confesses: %s sent him!", "Der falsche Mundschenk gesteht: %s hat ihn geschickt!");
        ball(text, "cup.caught", "The goblet was poisoned! Your guards take the false cupbearer away.", "Der Kelch war vergiftet! Deine Wachen führen den falschen Mundschenk ab.");
        ball(text, "cup.purse", "In his pocket your guards find %s. His pay, no doubt.", "In seiner Tasche finden deine Wachen %s. Wohl sein Lohn.");

        // ---- Der Streit
        ball(text, "quarrel.0.0", "%s: “That was MY place at the head of the line!”", "%s: „Ganz vorn in der Reihe stehe ICH!“");
        ball(text, "quarrel.0.1", "%s: “At your pace we would still be dancing in winter!”", "%s: „In Eurem Tempo tanzen wir noch im Winter!“");
        ball(text, "quarrel.0.2", "%s: “Say that again, and I shall step on your other foot as well!”", "%s: „Sagt das noch einmal, und ich trete Euch auch auf den anderen Fuß!“");
        ball(text, "quarrel.1.0", "%s: “You have been laughing at my hat all evening!”", "%s: „Ihr lacht schon den ganzen Abend über meinen Hut!“");
        ball(text, "quarrel.1.1", "%s: “That is a hat? I thought a chicken had died up there!”", "%s: „Das ist ein Hut? Ich dachte, da oben wäre ein Huhn gestorben!“");
        ball(text, "quarrel.1.2", "%s: “Come outside and say that to my sword!”", "%s: „Kommt mit hinaus und sagt das meinem Schwert!“");
        ball(text, "quarrel.2.0", "%s: “Your cows are grazing on my side of the river!”", "%s: „Eure Kühe weiden auf meiner Seite des Flusses!“");
        ball(text, "quarrel.2.1", "%s: “Because the grass over there is better looked after than your people!”", "%s: „Weil dort das Gras besser gepflegt ist als Eure Leute!“");
        ball(text, "quarrel.2.2", "%s: “One more word, and I shall fetch the cows myself. And your castle with them!”", "%s: „Noch ein Wort, und ich hole mir die Kühe. Und Eure Burg gleich dazu!“");
        ball(text, "quarrel.hint", "Everyone looks at you. Click one of the two before they come to blows!", "Alle schauen dich an. Klick einen der beiden an, bevor sie sich prügeln!");
        ball(text, "quarrel.ignored", "Nobody said a word. Both storm out of the hall.", "Niemand hat etwas gesagt. Beide stürmen aus dem Saal.");
        ball(text, "quarrel.role", "Red in the face", "Rot im Gesicht");
        ball(text, "quarrel.ask", "Well? What do you say? Who is right – I or %s?", "Nun? Was sagt Ihr dazu? Wer hat recht – ich oder %s?");
        ball(text, "quarrel.joke", "Make a joke", "Einen Scherz machen");
        ball(text, "quarrel.side", "You are right.", "Ihr habt recht.");
        ball(text, "quarrel.toast", "We shall drink to that, all three of us!", "Darauf trinken wir jetzt, alle drei!");
        ball(text, "quarrel.out", "Out! Both of you!", "Hinaus! Alle beide!");
        ball(text, "quarrel.joke.good", "… Pfff. All right. That was a good one. Come here, old friend.", "… Pfff. Na gut. Der war nicht schlecht. Kommt her, alter Freund.");
        ball(text, "quarrel.joke.bad", "Do you find this funny?! I do not!", "Findet Ihr das komisch?! Ich nicht!");
        ball(text, "quarrel.side.answer", "There! You see? I shall not forget that.", "Da hört Ihr es! Das werde ich Euch nicht vergessen.");
        ball(text, "quarrel.toast.answer", "Hm. With this wine it really is hard to stay angry.", "Hm. Bei diesem Wein kann man wirklich schlecht böse bleiben.");
        ball(text, "quarrel.out.answer", "You are throwing ME out? That will have consequences!", "Ihr werft MICH hinaus? Das wird ein Nachspiel haben!");
        ball(text, "quarrel.leaves", "%s leaves the ball without a word.", "%s verlässt den Ball ohne ein Wort.");
        ball(text, "quarrel.thrown", "Both leave the hall. For a moment you could hear a pin drop.", "Beide verlassen den Saal. Einen Augenblick lang könnte man eine Nadel fallen hören.");

        // ---- Befehle
        ball(text, "command.off", "The ball is over.", "Der Ball ist beendet.");
        ball(text, "command.none", "That only works while guests are standing around in your hall.", "Das geht nur, solange in deinem Saal Gäste herumstehen.");
    }
}
