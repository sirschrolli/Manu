package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Geschenken, Gesandtschaften, Mündeln und Pfändern (seit 2.0). */
final class EmbassyLang {
    private EmbassyLang() {}

    /** Was jemand sagt: in Anführungszeichen, davor sein Name. */
    private static void says(WarLang.Text text, String key, String english, String deutsch) {
        text.add(key, "%1$s: “" + english + "”", "%1$s: „" + deutsch + "“");
    }

    private static void offer(WarLang.Text text, String id, String english, String deutsch, String does, String tut, String about, String dazu) {
        text.add("gui.kingdomsatwar.envoy.offer." + id, english, deutsch);
        text.add("gui.kingdomsatwar.envoy.do." + id, does, tut);
        text.add("gui.kingdomsatwar.envoy.offer." + id + ".desc", about, dazu);
    }

    static void register(WarLang.Text text) {
        // ---- beim Gesandten
        offer(text, "gift_purse", "Purse of coins", "Münzbeutel", "Give", "Geben", "A small gift that is always welcome. A realm accepts one gift every two days.",
                "Ein kleines Geschenk, das immer gern gesehen ist. Alle zwei Tage nimmt ein Reich ein Geschenk an.");
        offer(text, "gift_wish", "Heart's desire", "Herzenswunsch", "Give", "Geben", "What this court longs for this week. It pleases them twice as much as money.",
                "Was sich dieser Hof diese Woche wünscht. Darüber freuen sie sich mehr als doppelt so sehr wie über Geld.");
        offer(text, "gift_chest", "Treasure chest", "Prunktruhe", "Give", "Geben", "A chest full of treasures, opened before the whole court. Nothing impresses them more.",
                "Eine Truhe voller Kostbarkeiten, vor dem ganzen Hof geöffnet. Nichts beeindruckt sie mehr.");
        text.add("gui.kingdomsatwar.envoy.more", "▼ %s more", "▼ %s weitere");
        offer(text, "ward", "Take in a ward", "Mündel aufnehmen", "Agree", "Zusagen",
                "A young relative of the ruler lives at your court for ten days, as a pledge of peace. Until then their realm will not attack you. Look after them well.",
                "Ein junger Verwandter des Herrschers lebt zehn Tage an deinem Hof, als Pfand für den Frieden. Solange greift sein Reich dich nicht an. Sorge gut für ihn.");
        offer(text, "pledge", "Peace for a pledge", "Frieden mit Pfand", "Agree", "Zusagen",
                "One of your soldiers goes to their court for ten days, and there is peace without blood money. He returns with one rank more, unless you break the peace.",
                "Einer deiner Soldaten geht für zehn Tage an ihren Hof, und es ist Frieden ohne Sühnegeld. Er kehrt mit einem Rang mehr zurück – es sei denn, du brichst den Frieden.");
        offer(text, "embargo", "Trade embargo", "Handelssperre", "Impose", "Verhängen",
                "No one from your market trades with this realm any more. Every day the pressure grows, and once it is full, they give in, without a war. Other realms that like you can join.",
                "Niemand von deinem Markt handelt mehr mit diesem Reich. Jeden Tag wächst der Druck, und ist er voll, geben sie nach – ganz ohne Krieg. Andere Reiche, die dich mögen, können mitmachen.");
        offer(text, "embargo_lift", "Your trade embargo", "Deine Handelssperre", "Lift", "Aufheben", "The goods may pass again. They will be relieved.", "Die Waren dürfen wieder durch. Man wird dort aufatmen.");
        offer(text, "embargo_join", "Joint embargo", "Gemeinsame Sperre", "Ask", "Bitten", "With every realm that joins, the pressure grows faster.", "Mit jedem Reich, das mitmacht, wächst der Druck schneller.");

        // ---- Handelssperre
        text.add("embargo.kingdomsatwar.title", "Embargo", "Handelssperre");
        text.add("embargo.kingdomsatwar.note", "pressure without a war", "Druck machen ohne Krieg");
        text.add("embargo.kingdomsatwar.pressure", "pressure %1$s of 100, +%2$s a day", "Druck %1$s von 100, jeden Tag +%2$s");
        text.add("embargo.kingdomsatwar.friends", "joined: %s", "es machen mit: %s");
        text.add("embargo.kingdomsatwar.join.note", "against %1$s: +%2$s pressure a day", "gegen %1$s: jeden Tag +%2$s Druck");
        text.add("embargo.kingdomsatwar.no.friend", "they would have to like you better for that", "dafür müssten sie dich lieber mögen");
        text.add("embargo.kingdomsatwar.no.market", "without a market in your settlement nobody would notice", "ohne Markt in deiner Siedlung würde das niemand merken");
        text.add("embargo.kingdomsatwar.no.treaty", "you have a treaty with them", "ihr habt einen Vertrag");
        text.add("embargo.kingdomsatwar.no.many", "you can only watch over %s embargoes at a time", "mehr als %s Sperren zugleich kannst du nicht überwachen");
        text.add("embargo.kingdomsatwar.no.ward", "not as long as one of theirs is a guest at your court", "nicht, solange einer der Ihren Gast an deinem Hof ist");
        text.add("embargo.kingdomsatwar.sealed", "not as long as your embargo is in force", "nicht, solange deine Handelssperre gilt");
        text.add("embargo.kingdomsatwar.done", "From today no one trades with %s any more", "Ab heute handelt niemand mehr mit %s");
        text.add("embargo.kingdomsatwar.hint", "Embargo against %s: keep your eyes open at night. Smugglers will try to sneak past your settlement.", "Handelssperre gegen %s: Halte nachts die Augen offen. Schmuggler werden versuchen, an deiner Siedlung vorbeizuschleichen.");
        text.add("embargo.kingdomsatwar.lifted", "The embargo against %s is lifted", "Die Handelssperre gegen %s ist aufgehoben");
        text.add("embargo.kingdomsatwar.joined", "%1$s joins the embargo against %2$s", "%1$s macht bei der Sperre gegen %2$s mit");
        text.add("embargo.kingdomsatwar.day", "Embargo against %1$s: pressure %2$s of 100", "Handelssperre gegen %1$s: Druck %2$s von 100");
        text.add("embargo.kingdomsatwar.full", "The embargo weighs heavily on %1$s. They will soon send someone.", "Die Handelssperre drückt %1$s schwer. Bald werden sie jemanden schicken.");
        text.add("embargo.kingdomsatwar.yield.ask", "%1$s asks you to end this. Our markets are empty, our people are grumbling. Name your price.", "%1$s bittet dich, damit aufzuhören. Unsere Märkte sind leer, die Leute murren. Nenn deinen Preis.");
        text.add("embargo.kingdomsatwar.yield.gold", "%s, at once", "%s, auf einen Schlag");
        text.add("embargo.kingdomsatwar.yield.tribute", "Tribute: %s every day", "Tribut: jeden Tag %s");
        text.add("embargo.kingdomsatwar.yield.alliance", "An alliance. We want to be friends.", "Ein Bündnis. Wir wollen Freunde sein.");
        text.add("embargo.kingdomsatwar.won.0", "%s has given in and paid. The embargo is over.", "%s hat nachgegeben und gezahlt. Die Handelssperre ist vorbei.");
        text.add("embargo.kingdomsatwar.won.1", "%s has given in and pays you tribute from now on. Collect it from their envoy.", "%s hat nachgegeben und zahlt dir ab jetzt Tribut. Hol ihn dir bei ihrem Gesandten ab.");
        text.add("embargo.kingdomsatwar.won.2", "%s has given in. You are now allies.", "%s hat nachgegeben. Ihr seid jetzt Verbündete.");

        // ---- Schmuggler
        text.add("smuggler.kingdomsatwar.name", "Hooded man", "Vermummter");
        text.add("smuggler.kingdomsatwar.title", "Smugglers", "Schmuggler");
        text.add("smuggler.kingdomsatwar.role", "in the middle of the night", "mitten in der Nacht");
        text.add("smuggler.kingdomsatwar.ask", "Psst! Not so loud! We … we are just taking a walk. With a crate. To %s. Surely we can settle this?", "Pst! Nicht so laut! Wir … wir gehen nur spazieren. Mit einer Kiste. Nach %s. Da lässt sich doch bestimmt etwas machen?");
        text.add("smuggler.kingdomsatwar.answer.seize", "These goods are seized!", "Diese Ware ist beschlagnahmt!");
        text.add("smuggler.kingdomsatwar.answer.bribe", "For %s I have seen nothing.", "Für %s habe ich nichts gesehen.");
        text.add("smuggler.kingdomsatwar.answer.go", "Your people are hungry. Go on.", "Eure Leute haben Hunger. Geht weiter.");
        text.add("smuggler.kingdomsatwar.line.other", "Only those who rule this settlement may stop them.", "Aufhalten darf sie nur, wer in dieser Siedlung das Sagen hat.");
        text.add("smuggler.kingdomsatwar.seized", "You have seized the smuggled goods for %1$s. Pressure: %2$s of 100", "Du hast die Schmuggelware für %1$s beschlagnahmt. Druck: %2$s von 100");
        text.add("smuggler.kingdomsatwar.bribed", "You pocket %s and have seen nothing. The embargo weighs less now.", "Du steckst %s ein und hast nichts gesehen. Die Sperre drückt jetzt weniger.");
        text.add("smuggler.kingdomsatwar.spared", "You let them go. In %s they will not forget that.", "Du lässt sie ziehen. In %s vergisst man dir das nicht.");
        text.add("smuggler.kingdomsatwar.through", "During the night smuggled goods for %s slipped past your settlement.", "In der Nacht ist Schmuggelware für %s an deiner Siedlung vorbeigekommen.");
        text.add("embassy.kingdomsatwar.command.embargo", "Embargo against %1$s: pressure %2$s", "Handelssperre gegen %1$s: Druck %2$s");
        text.add("embassy.kingdomsatwar.command.smugglers", "Smugglers are on their way.", "Schmuggler sind unterwegs.");
        text.add("gift.kingdomsatwar.purse", "a friendly gesture", "eine freundliche Geste");
        text.add("gift.kingdomsatwar.chest", "gold, silk and jewels", "Gold, Seide und Edelsteine");
        text.add("gift.kingdomsatwar.wish", "this week they long for %1$s × %2$s", "diese Woche wünschen sie sich %1$s × %2$s");
        text.add("gift.kingdomsatwar.wish.missing", "they long for %1$s × %2$s (you have %3$s)", "sie wünschen sich %1$s × %2$s (du hast %3$s)");
        text.add("gift.kingdomsatwar.wait", "they will gladly accept another gift in %s days", "in %s Tagen nehmen sie gern wieder ein Geschenk an");
        text.add("gift.kingdomsatwar.wait.one", "they will gladly accept another gift tomorrow", "morgen nehmen sie gern wieder ein Geschenk an");
        text.add("gift.kingdomsatwar.done.purse", "Your purse", "Dein Beutel Münzen");
        text.add("gift.kingdomsatwar.done.chest", "Your treasure chest", "Deine Prunktruhe");
        text.add("gift.kingdomsatwar.done.wish", "Your gift (%s)", "Dein Geschenk (%s)");
        text.add("gift.kingdomsatwar.thanks", "%1$s has pleased them: they are now %2$s", "%1$s hat sie gefreut: Jetzt sind sie dir %2$s gesinnt");

        // ---- die Gesandtschaft
        text.add("embassy.kingdomsatwar.title", "Embassy", "Gesandtschaft");
        text.add("embassy.kingdomsatwar.envoy", "%1$s, envoy of %2$s", "%1$s, Bote aus %2$s");
        text.add("embassy.kingdomsatwar.bearer", "%s, bearer", "%s, Träger");
        text.add("embassy.kingdomsatwar.purse", "A purse with %s", "Ein Beutel mit %s");
        text.add("embassy.kingdomsatwar.many", "%1$s × %2$s", "%1$s × %2$s");
        text.add("embassy.kingdomsatwar.greet.friendly", "%1$s sends you greetings, %2$s, and a gift. Choose what pleases you most.",
                "%1$s lässt dich grüßen, %2$s, und schickt dir eine Gabe. Such dir aus, was dir am besten gefällt.");
        text.add("embassy.kingdomsatwar.greet.warm", "%2$s! %1$s speaks of you as of a brother in arms. Open the chest and choose, it comes from the heart.",
                "%2$s! %1$s spricht von dir wie von einem Waffenbruder. Such dir etwas aus der Truhe aus, es kommt von Herzen.");
        says(text, "embassy.kingdomsatwar.line.coming", "We are on our way to your banner.", "Wir sind auf dem Weg zu deinem Banner.");
        says(text, "embassy.kingdomsatwar.line.going", "Farewell! We will tell them at home how kindly you received us.", "Leb wohl! Zu Hause erzählen wir, wie freundlich du uns empfangen hast.");
        says(text, "embassy.kingdomsatwar.line.other", "Our gift is for the lord of this settlement.", "Unsere Gabe ist für den Herrn dieser Siedlung.");
        says(text, "embassy.kingdomsatwar.line.given", "%2$s – may it bring you joy!", "%2$s – möge es dir Freude machen!");
        text.add("embassy.kingdomsatwar.left", "The envoys of %1$s could not wait any longer. They left a gift for you: %2$s", "Die Boten aus %1$s konnten nicht länger warten. Sie haben ihre Gabe für dich dagelassen: %2$s");

        // ---- Mündel
        text.add("ward.kingdomsatwar.title", "Ward", "Mündel");
        text.add("ward.kingdomsatwar.name", "%1$s of %2$s", "%1$s aus %2$s");
        text.add("ward.kingdomsatwar.left", "stays %s more days", "bleibt noch %s Tage");
        text.add("ward.kingdomsatwar.note", "a young relative of the ruler, for %s days", "ein junger Verwandter des Herrschers, für %s Tage");
        text.add("ward.kingdomsatwar.done", "%1$s of %2$s is on the way to your settlement", "%1$s aus %2$s macht sich auf den Weg in deine Siedlung");
        text.add("ward.kingdomsatwar.no.town", "for that you need a settlement that is at least a village", "dafür brauchst du eine Siedlung, die wenigstens ein Dorf ist");
        text.add("ward.kingdomsatwar.no.here", "one of theirs already lives at your court", "einer der Ihren lebt schon an deinem Hof");
        text.add("ward.kingdomsatwar.no.many", "you can look after %s wards at most", "du kannst dich höchstens um %s Mündel kümmern");
        text.add("ward.kingdomsatwar.no.wait", "the next one comes in %s days at the earliest", "frühestens in %s Tagen kommt wieder jemand");
        text.add("ward.kingdomsatwar.no.trust", "they do not trust you enough for that", "dafür vertrauen sie dir nicht genug");
        text.add("ward.kingdomsatwar.mood.happy", "I have not laughed this much for years. Do I really have to go home again?", "So viel gelacht habe ich seit Jahren nicht. Muss ich wirklich wieder nach Hause?");
        text.add("ward.kingdomsatwar.mood.fine", "Your people are kind to me. There is so much to see here!", "Deine Leute sind freundlich zu mir. Hier gibt es so viel zu sehen!");
        text.add("ward.kingdomsatwar.mood.sad", "I miss my home. Nobody here has time for me.", "Ich habe Heimweh. Hier hat niemand Zeit für mich.");
        text.add("ward.kingdomsatwar.mood.miserable", "I am counting the days until I may leave.", "Ich zähle die Tage, bis ich wieder fort darf.");
        text.add("ward.kingdomsatwar.wish.item.brave", "At home the knights let me watch them train. I would love to have one of these: %s.",
                "Zu Hause durfte ich den Rittern beim Üben zusehen. Wie gern hätte ich so etwas: %s.");
        text.add("ward.kingdomsatwar.wish.item.clever", "The evenings are long, and I want to write down everything I learn here. For that I need: %s.",
                "Die Abende sind lang, und ich will alles aufschreiben, was ich hier lerne. Dafür brauche ich: %s.");
        text.add("ward.kingdomsatwar.wish.item.merry", "Do you know what would make this day perfect? I will only say: %s!", "Weißt du, was diesen Tag vollkommen machen würde? Ich sage nur: %s!");
        text.add("ward.kingdomsatwar.wish.sight", "Everyone tells me about it, but nobody takes me there. Will you show it to me? %s", "Alle erzählen mir davon, aber keiner nimmt mich mit. Zeigst du es mir? %s");
        text.add("ward.kingdomsatwar.wish.story.brave", "Tell me a story from your life! But a real one, with swords, please.", "Erzähl mir etwas aus deinem Leben! Aber etwas Richtiges, mit Schwertern, bitte.");
        text.add("ward.kingdomsatwar.wish.story.clever", "Tell me something about yourself. I always wonder how one begins with nothing and ends up with a town.",
                "Erzähl mir etwas von dir. Ich frage mich immer, wie man mit nichts anfängt und am Ende eine Stadt hat.");
        text.add("ward.kingdomsatwar.wish.story.merry", "Everybody is so solemn today. Do you know anything that makes one laugh?", "Alle sind heute so feierlich. Weißt du nicht etwas, worüber man lachen kann?");
        text.add("ward.kingdomsatwar.answer.item", "Here, this is for you: %s", "Hier, das ist für dich: %s");
        text.add("ward.kingdomsatwar.answer.sight", "Come along, I will show you!", "Komm mit, ich zeige es dir!");
        text.add("ward.kingdomsatwar.answer.story.brave", "How I stood before a dragon for the first time", "Wie ich zum ersten Mal vor einem Drachen stand");
        text.add("ward.kingdomsatwar.answer.story.clever", "How a campfire became this settlement", "Wie aus einem Lagerfeuer diese Siedlung wurde");
        text.add("ward.kingdomsatwar.answer.story.merry", "How a goat butted me into the village pond", "Wie mich eine Ziege in den Dorfteich gestoßen hat");
        text.add("ward.kingdomsatwar.answer.ransom", "I will only let you go for a ransom.", "Ich lasse dich nur gegen Lösegeld gehen.");
        text.add("ward.kingdomsatwar.ransom.ask", "You … you would not do that. My family trusted you!", "Das … das würdest du nicht tun. Meine Familie hat dir vertraut!");
        text.add("ward.kingdomsatwar.ransom.yes", "I want %s for you.", "Ich will %s für dich.");
        text.add("ward.kingdomsatwar.ransom.no", "Forget it. You are my guest.", "Vergiss es. Du bist mein Gast.");
        says(text, "ward.kingdomsatwar.line.granted", "Thank you! I will never forget this.", "Danke! Das vergesse ich dir nie.");
        says(text, "ward.kingdomsatwar.line.story", "Wonderful! I have to tell them that at home!", "Herrlich! Das muss ich zu Hause erzählen!");
        says(text, "ward.kingdomsatwar.line.bored", "Hm. That is … nice.", "Hm. Das ist … nett.");
        says(text, "ward.kingdomsatwar.line.follows", "I am right behind you!", "Ich bin gleich hinter dir!");
        says(text, "ward.kingdomsatwar.line.tired", "Good night! I am going to bed.", "Gute Nacht! Ich gehe schlafen.");
        says(text, "ward.kingdomsatwar.line.other", "I am a guest of the lord of this settlement.", "Ich bin zu Gast beim Herrn dieser Siedlung.");
        text.add("ward.kingdomsatwar.home.happy", "%1$s has returned to %2$s and tells everyone about you. They send you gold and their banner; they are now %3$s.",
                "%1$s ist nach %2$s heimgekehrt und erzählt allen von dir. Sie schicken dir Gold und ihr Banner; jetzt sind sie dir %3$s gesinnt.");
        text.add("ward.kingdomsatwar.home.fine", "%1$s has returned to %2$s and speaks well of you. They are now %3$s.", "%1$s ist nach %2$s heimgekehrt und spricht gut von dir. Jetzt sind sie dir %3$s gesinnt.");
        text.add("ward.kingdomsatwar.home.sad", "%1$s has returned to %2$s without saying much. They are still %3$s.", "%1$s ist nach %2$s heimgekehrt und hat nicht viel erzählt. Sie sind dir weiter %3$s gesinnt.");
        text.add("ward.kingdomsatwar.home.miserable", "%1$s has returned to %2$s and complains about your court. They are now %3$s.", "%1$s ist nach %2$s heimgekehrt und klagt über deinen Hof. Jetzt sind sie dir %3$s gesinnt.");
        text.add("ward.kingdomsatwar.sold", "%1$s has paid %2$s for %3$s. All realms hear what your hospitality is worth.", "%1$s hat %2$s für %3$s bezahlt. Alle Reiche hören, was deine Gastfreundschaft wert ist.");
        text.add("ward.kingdomsatwar.fled", "%1$s has fled from your court. %2$s is outraged, and the others have heard of it too.", "%1$s ist von deinem Hof geflohen. %2$s ist empört, und auch die anderen haben davon gehört.");
        text.add("ward.kingdomsatwar.recalled", "%2$s has called %1$s home.", "%2$s hat %1$s nach Hause gerufen.");

        // ---- Pfand
        text.add("pledge.kingdomsatwar.none", "one of your soldiers would have to be here with you", "dafür müsste einer deiner Soldaten hier bei dir sein");
        text.add("pledge.kingdomsatwar.note", "%1$s goes with them for %2$s days", "%1$s geht für %2$s Tage mit ihnen");
        text.add("pledge.kingdomsatwar.done", "%1$s goes to the court of %2$s, and there is peace", "%1$s geht an den Hof von %2$s, und es ist Frieden");
        text.add("pledge.kingdomsatwar.back", "%1$s is back from %2$s. Their knights have taught him a lot.", "%1$s ist aus %2$s zurück. Ihre Ritter haben ihm viel beigebracht.");
        text.add("pledge.kingdomsatwar.broken", "You broke the peace. %1$s is now a prisoner of %2$s.", "Du hast den Frieden gebrochen. %1$s ist jetzt ein Gefangener: %2$s lässt ihn nur gegen Geld wieder frei.");

        // ---- Befehl
        text.add("embassy.kingdomsatwar.command.sent", "An embassy of %s is on its way.", "Eine Gesandtschaft aus %s ist unterwegs.");
        text.add("embassy.kingdomsatwar.command.no", "You need a settlement of your own, and you have to be there.", "Dafür brauchst du eine eigene Siedlung, und du musst dort sein.");
        text.add("embassy.kingdomsatwar.command.ward", "%1$s of %2$s is on the way.", "%1$s aus %2$s ist unterwegs.");
        text.add("embassy.kingdomsatwar.command.off", "All envoys and wards are gone.", "Alle Boten und Mündel sind fort.");
    }
}
