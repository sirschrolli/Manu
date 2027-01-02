package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Audienz, Gericht und Herold (seit 2.0). */
final class CourtLang {
    private CourtLang() {}

    private static final String PLEA = "court.kingdomsatwar.plea.";
    private static final String TRIAL = "court.kingdomsatwar.trial.";

    /** Eine Bitte und die Antworten: je vier Texte (Antwort und was daraus wird, englisch und deutsch). */
    private static void plea(WarLang.Text text, String id, String english, String deutsch, String... choices) {
        text.add(PLEA + id, english, deutsch);
        for (int i = 0; i + 3 < choices.length; i += 4) {
            String key = PLEA + id + "." + (i / 4 + 1);
            text.add(key, choices[i], choices[i + 1]);
            text.add(key + ".then", choices[i + 2], choices[i + 3]);
        }
    }

    /** Was am nächsten Tag davon kommt ({@code how}: leer, {@code .good} oder {@code .bad}). */
    private static void later(WarLang.Text text, String id, int choice, String how, String english, String deutsch) {
        text.add(PLEA + id + "." + choice + ".later" + how, english, deutsch);
    }

    /** Ein Streit: Titel, Klage, Verteidigung, drei Zeugen (wer und was er sagt) und die Wahrheit, immer englisch und deutsch. */
    private static void trial(WarLang.Text text, String id, String... t) {
        String[] keys = {"", ".accuse", ".defend", ".w1.who", ".w1", ".w2.who", ".w2", ".w3.who", ".w3", ".truth"};
        for (int i = 0; i < keys.length; i++) {
            text.add(TRIAL + id + keys[i], t[2 * i], t[2 * i + 1]);
        }
    }

    private static void who(WarLang.Text text, String trade, String english, String mann, String frau) {
        text.add("court.kingdomsatwar.trade." + trade, english, mann);
        text.add("court.kingdomsatwar.trade." + trade + ".female", english, frau);
    }

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.courtier", "Courtier", "Gast bei Hof");
        general(text);
        pleas(text);
        trials(text);
        herald(text);
    }

    private static void general(WarLang.Text text) {
        text.add("court.kingdomsatwar.opens", "⚖ The audience is open. %s people want to see you today.", "⚖ Die Audienz ist eröffnet. Heute wollen %s Leute zu dir.");
        text.add("court.kingdomsatwar.opens.one", "⚖ The audience is open. Someone wants to see you today.", "⚖ Die Audienz ist eröffnet. Heute will noch jemand zu dir.");
        text.add("court.kingdomsatwar.night", "No one holds court at night. Come back in daylight.", "Nachts hält niemand Hof. Komm bei Tageslicht wieder.");
        text.add("court.kingdomsatwar.nobody", "You have heard everyone for today. New people will come tomorrow.", "Heute hast du schon alle angehört. Morgen kommen neue Leute.");
        text.add("court.kingdomsatwar.pause", "The people are waiting. Sit down again when you are ready.", "Die Leute warten. Setz dich wieder, wenn du so weit bist.");
        text.add("court.kingdomsatwar.waits", "%s is waiting for your answer.", "%s wartet auf deine Antwort.");
        text.add("court.kingdomsatwar.listen", "[Listen]", "[Anhören]");
        text.add("court.kingdomsatwar.listen.tip", "Or type /kaw hof, or right-click your guest", "Oder gib /kaw hof ein, oder klick deinen Gast rechts an");
        text.add("court.kingdomsatwar.status", "⚖ At your court: %1$s people heard, %2$s times judged rightly, %3$s times wrongly.", "⚖ An deinem Hof: %1$s Leute angehört, %2$s mal richtig geurteilt, %3$s mal falsch.");
        text.add("court.kingdomsatwar.status.sit", "People are waiting today. Sit down on a throne in your settlement.", "Heute warten Leute auf dich. Setz dich in deiner Siedlung auf einen Thron.");
        text.add("court.kingdomsatwar.command.new", "People are waiting at court. Sit down on your throne.", "Am Hof warten Leute. Setz dich auf deinen Thron.");
        text.add("court.kingdomsatwar.command.here", "this fine place", "diesem schönen Ort");
        text.add("court.kingdomsatwar.closes", "⚖ The audience is over: %1$s heard, mood %2$s.", "⚖ Die Audienz ist zu Ende: %1$s angehört, Stimmung %2$s.");
        text.add("court.kingdomsatwar.not_you", "%1$s wants to see %2$s.", "%1$s will zu %2$s.");
        text.add("court.kingdomsatwar.soon", "%s needs a moment.", "%s braucht noch einen Augenblick.");
        text.add("court.kingdomsatwar.queue", "%s is waiting in line.", "%s steht noch an.");
        text.add("court.kingdomsatwar.poor", "You need %s for that.", "Dafür brauchst du %s.");
        text.add("court.kingdomsatwar.rumour", "You hear a whisper: %1$s, %2$s.", "Es wird geflüstert: %1$s, %2$s.");
        text.add("court.kingdomsatwar.rumour.none", "None of that was new. The money is gone anyway.", "Neu war davon nichts. Das Geld ist trotzdem weg.");
        text.add("court.kingdomsatwar.recruit", "%s now serves you as a spearman.", "%s dient dir jetzt als Speerträger.");
        text.add("court.kingdomsatwar.recruit.full", "Your army is full. %s becomes a night watchman instead, and you get your money back.",
                "Dein Heer ist voll. %s wird stattdessen Nachtwächter, und du bekommst dein Geld zurück.");
        text.add("court.kingdomsatwar.called", "The people now call you “%s”.", "Das Volk nennt dich jetzt „%s“.");
        text.add("court.kingdomsatwar.news", "✉ News from court: %s", "✉ Nachricht vom Hof: %s");
        text.add("court.kingdomsatwar.news.coins", "You receive %s.", "Du bekommst %s.");
        text.add("court.kingdomsatwar.news.lost", "That costs you %s.", "Das kostet dich %s.");
        text.add("court.kingdomsatwar.epithet.just", "the Just", "der Gerechte");
        text.add("court.kingdomsatwar.epithet.just.female", "the Just", "die Gerechte");
        text.add("court.kingdomsatwar.epithet.fickle", "the Fickle", "der Launische");
        text.add("court.kingdomsatwar.epithet.fickle.female", "the Fickle", "die Launische");
        text.add("court.kingdomsatwar.epithet.stern", "the Stern", "der Strenge");
        text.add("court.kingdomsatwar.epithet.stern.female", "the Stern", "die Strenge");
        text.add("court.kingdomsatwar.epithet.mild", "the Mild", "der Milde");
        text.add("court.kingdomsatwar.epithet.mild.female", "the Mild", "die Milde");
        text.add("court.kingdomsatwar.epithet.generous", "the Generous", "der Großzügige");
        text.add("court.kingdomsatwar.epithet.generous.female", "the Generous", "die Großzügige");
        text.add("court.kingdomsatwar.epithet.cold", "the Cold", "der Kalte");
        text.add("court.kingdomsatwar.epithet.cold.female", "the Cold", "die Kalte");

        text.add("gui.kingdomsatwar.court.title", "Audience", "Audienz");
        text.add("gui.kingdomsatwar.court.waiting", "%s more waiting", "%s warten noch");
        text.add("gui.kingdomsatwar.court.waiting.one", "1 more waiting", "Einer wartet noch");
        text.add("gui.kingdomsatwar.court.last", "Last one today", "Für heute der Letzte");
        text.add("gui.kingdomsatwar.court.next", "Next, please!", "Der Nächste, bitte!");
        text.add("gui.kingdomsatwar.court.close", "Close the audience", "Die Audienz schließen");
        text.add("gui.kingdomsatwar.court.mood", "Mood %s", "Stimmung %s");
        text.add("gui.kingdomsatwar.court.fame", "Reputation %s", "Ansehen %s");
        text.add("gui.kingdomsatwar.court.poor", "You do not have that much money with you.", "So viel Geld hast du nicht dabei.");
        text.add("gui.kingdomsatwar.court.trial", "Court: %s", "Gericht: %s");
        text.add("gui.kingdomsatwar.court.accuser", "Accuses", "Klagt an");
        text.add("gui.kingdomsatwar.court.accused", "Accused", "Angeklagt");
        text.add("gui.kingdomsatwar.court.questions.2", "You can hear two witnesses. Then you judge.", "Zwei Zeugen kannst du hören. Dann urteilst du.");
        text.add("gui.kingdomsatwar.court.questions.1", "You can hear one more witness.", "Einen Zeugen kannst du noch hören.");
        text.add("gui.kingdomsatwar.court.questions.0", "Now it is up to you.", "Jetzt liegt es bei dir.");
        text.add("gui.kingdomsatwar.court.truth", "What really happened", "Was wirklich geschah");
        text.add("gui.kingdomsatwar.court.verdict.0", "Fine", "Geldbuße");
        text.add("gui.kingdomsatwar.court.verdict.1", "Dungeon", "Kerker");
        text.add("gui.kingdomsatwar.court.verdict.2", "Mercy", "Gnade");
        text.add("gui.kingdomsatwar.court.verdict.3", "Acquittal", "Freispruch");
        text.add("gui.kingdomsatwar.court.verdict.0.tip", "Guilty: pays a fine", "Schuldig: zahlt eine Buße");
        text.add("gui.kingdomsatwar.court.verdict.1.tip", "Guilty: three days of bread and water", "Schuldig: drei Tage Wasser und Brot");
        text.add("gui.kingdomsatwar.court.verdict.2.tip", "Guilty, but you forgive", "Schuldig, aber du verzeihst");
        text.add("gui.kingdomsatwar.court.verdict.3.tip", "Innocent", "Unschuldig");

        who(text, "peasant", "Peasant", "Tagelöhner", "Tagelöhnerin");
        who(text, "farmer", "Farmer", "Bauer", "Bäuerin");
        who(text, "baker", "Baker", "Bäcker", "Bäckerin");
        who(text, "butcher", "Butcher", "Metzger", "Metzgerin");
        who(text, "mercenary", "Old soldier", "Alter Soldat", "Alte Soldatin");
        who(text, "shepherd", "Shepherd", "Hirte", "Hirtin");
        who(text, "innkeeper", "Innkeeper", "Wirt", "Wirtin");
        who(text, "scribe", "Scribe", "Schreiber", "Schreiberin");
        who(text, "mason", "Mason", "Steinmetz", "Steinmetzin");
        who(text, "child", "Child", "Ein Junge", "Ein Mädchen");
        who(text, "peddler", "Minstrel", "Spielmann", "Händlerin");
        who(text, "glassblower", "Inventor", "Erfinder", "Erfinderin");
        who(text, "wanderer", "Stranger", "Fremder", "Fremde");
        who(text, "dungeon_trader", "Hooded figure", "Mann mit Kapuze", "Frau mit Kapuze");
        who(text, "merchant", "Merchant", "Kaufmann", "Kauffrau");
        who(text, "lumberjack", "Forester", "Förster", "Försterin");
        who(text, "smith", "Smith", "Schmied", "Schmiedin");
        who(text, "drover", "Horse dealer", "Pferdehändler", "Pferdehändlerin");
        who(text, "steward_merchant", "Lady", "Edelmann", "Edelfrau");
    }

    private static void pleas(WarLang.Text text) {
        plea(text, "well", "“The well on the lower road gives nothing but mud. We already walk as far as the brook, and the brook belongs to the ducks.”",
                "„Der Brunnen am unteren Weg gibt nur noch Schlamm. Wir laufen schon bis zum Bach, und der Bach gehört den Enten.“",
                "Dig a new well. I'll pay.", "Grabt einen neuen Brunnen. Ich bezahle.",
                "Three days later clear water bubbles up. The ducks have their brook back.", "Drei Tage später sprudelt klares Wasser. Die Enten haben ihren Bach zurück.",
                "Dig it yourselves. I'll provide the shovels.", "Grabt selbst. Die Schaufeln stelle ich.",
                "They dig. Loudly and crookedly, but they dig.", "Sie graben. Laut und schief, aber sie graben.",
                "Then drink beer.", "Dann trinkt eben Bier.",
                "Some laugh, some grumble. That evening the tavern is fuller than ever.", "Die einen lachen, die anderen murren. Am Abend ist das Wirtshaus so voll wie nie.");
        plea(text, "fence", "“My neighbour moves his fence at night. A hand's breadth every time! By now it stands right in my beetroots.”",
                "„Mein Nachbar versetzt nachts seinen Zaun. Jedes Mal eine Handbreit! Inzwischen steht er mitten in meinen Rüben.“",
                "The fence goes back to where it was.", "Der Zaun kommt zurück, wo er stand.",
                "The neighbour swears the fence wandered by itself. It certainly doesn't wander back by itself.", "Der Nachbar schwört, der Zaun sei von allein gewandert. Zurück wandert er jedenfalls nicht von allein.",
                "Share the beetroots.", "Teilt euch die Rüben.",
                "They stare at each other. Then both laugh. That evening there is beetroot soup for two families.", "Sie starren sich an. Dann lachen beide. Am Abend gibt es Rübensuppe für zwei Familien.",
                "Then the beetroots are mine now.", "Dann gehören die Rüben jetzt mir.",
                "You get twelve beetroots and two new enemies.", "Du bekommst zwölf Rüben und zwei neue Feinde.");
        plea(text, "recruit", "“I'm as strong as an ox, and I know which end of a sword to hold. Take me into your troop!”",
                "„Ich bin stark wie ein Ochse und weiß, an welchem Ende man ein Schwert anfasst. Nehmt mich in Eure Truppe!“",
                "Give him a spear.", "Gebt ihm einen Speer.",
                "He holds it at the right end. Mostly.", "Er hält ihn am richtigen Ende. Meistens.",
                "First you learn to read and write.", "Erst lernst du lesen und schreiben.",
                "He sighs. Two months later he finds the first mistakes in your treasurer's books.", "Er seufzt. Zwei Monate später findet er die ersten Rechenfehler deines Kämmerers.",
                "Go home, your mother is waiting.", "Geh heim, deine Mutter wartet.",
                "His mother is so relieved that she sends you a pie.", "Seine Mutter ist so erleichtert, dass sie dir einen Kuchen schickt.");
        plea(text, "wedding", "“I'm getting married, and my mother invited you without asking me. Now she's baking for a hundred people.”",
                "„Ich heirate, und meine Mutter hat Euch eingeladen, ohne mich zu fragen. Jetzt backt sie für hundert Leute.“",
                "I'll come, and the beer is on me.", "Ich komme, und das Bier geht auf mich.",
                "You dance with the bride, with her mother and, by accident, with a goat.", "Du tanzt mit der Braut, mit ihrer Mutter und aus Versehen mit einer Ziege.",
                "I'll send a present.", "Ich schicke ein Geschenk.",
                "A silver spoon. Her grandchildren will still show it around.", "Ein silberner Löffel. Den werden noch ihre Enkel vorzeigen.",
                "I have a war to wage.", "Ich habe einen Krieg zu führen.",
                "She nods bravely. The cake is said to have been excellent.", "Sie nickt tapfer. Die Torte soll hervorragend gewesen sein.");
        plea(text, "veteran", "“I served three lords and lost a toe doing it. Now nobody wants a guard with nine toes.”",
                "„Drei Herren habe ich gedient und dabei einen Zeh verloren. Jetzt will keiner einen Wächter mit neun Zehen.“",
                "You shall want for nothing here.", "Bei mir soll es dir gut gehen.",
                "He now sits by the gate every day and greets everyone. Even those in a hurry.", "Er sitzt jetzt jeden Tag am Tor und grüßt jeden. Auch die, die es eilig haben.",
                "Teach my people how to fence.", "Bring meinen Leuten das Fechten bei.",
                "After a week your soldiers swear like him and fence almost as well.", "Nach einer Woche fluchen deine Soldaten wie er und fechten fast so gut.",
                "Nine is one too few.", "Neun sind mir einer zu wenig.",
                "The hall goes very quiet.", "Es wird sehr still im Saal.");
        plea(text, "wolves", "“The wolves take a sheep from me every night. My dog doesn't even bark any more, he hides behind me.”",
                "„Die Wölfe holen mir jede Nacht ein Schaf. Mein Hund bellt schon gar nicht mehr, der versteckt sich hinter mir.“",
                "My hunters will keep watch tonight.", "Meine Jäger wachen heute Nacht.",
                "By morning the forest is quiet. The dog acts as if it had been his doing.", "Am Morgen ist Ruhe im Wald. Der Hund tut so, als wäre er es gewesen.",
                "Here, take a bigger dog as well.", "Hier, nimm noch einen größeren Hund.",
                "The new dog is the size of a calf and starts by licking his whole face.", "Der neue Hund ist groß wie ein Kalb und leckt ihm als Erstes das ganze Gesicht ab.",
                "Count your sheep with your eyes open.", "Zähl deine Schafe eben mit offenen Augen.",
                "He counts. There are fewer of them every time.", "Er zählt. Es werden trotzdem weniger.");
        plea(text, "honey", "“I don't want anything. My bees were busy, and my grandmother says you may also bring something for once.”",
                "„Ich will gar nichts. Meine Bienen waren fleißig, und meine Oma sagt, man darf auch mal was hinbringen.“",
                "Sit down, eat with us!", "Setz dich, iss mit uns!",
                "She stays until dessert and introduces every single bee.", "Sie bleibt bis zum Nachtisch und stellt dir jede Biene einzeln vor.",
                "Thank you, that is kind of you.", "Danke, das ist lieb von dir.",
                "She beams and runs back to her bees.", "Sie strahlt und läuft zurück zu ihren Bienen.",
                "I want a crate of that every week.", "Davon will ich jetzt jede Woche eine Kiste.",
                "She nods. She was beaming before.", "Sie nickt. Gestrahlt hat sie vorher.");
        plea(text, "drunk", "“Your soldiers made a bet who could lift my bar counter. All of them could. Now I have two halves of a counter.”",
                "„Eure Soldaten haben gewettet, wer meinen Tresen hochheben kann. Alle konnten es. Jetzt habe ich zwei halbe Tresen.“",
                "I'll pay for a new one.", "Ich zahle dir einen neuen.",
                "The new one is oak. That very evening eight men check how heavy it is.", "Der neue ist aus Eiche. Noch am selben Abend prüfen acht Mann, wie schwer er ist.",
                "The culprits will rebuild it.", "Die Übeltäter bauen ihn wieder auf.",
                "It is crooked, but you can see that everyone made an effort.", "Er steht schief, aber man sieht, dass sich alle Mühe gegeben haben.",
                "And who won?", "Und wer hat gewonnen?",
                "“The cook.” Nobody had put money on the cook.", "„Der Koch.“ Auf den Koch hatte niemand gesetzt.");
        plea(text, "dragon", "“A shadow flew over my farm, as big as the barn. Since then my cows give nothing but butter.”",
                "„Über meinen Hof ist ein Schatten geflogen, so groß wie die Scheune. Seitdem geben meine Kühe nur noch Butter.“",
                "I'll have the sky watched.", "Ich lasse den Himmel bewachen.",
                "Two men now stare upwards all day. One of them has already fallen into the well.", "Zwei Mann starren jetzt den ganzen Tag nach oben. Einer ist schon in den Brunnen gefallen.",
                "Dragons don't eat cows.", "Drachen fressen doch keine Kühe.",
                "“They do”, says the whole hall at once.", "„Doch“, sagt der ganze Saal gleichzeitig.",
                "Butter? I'll buy it from you.", "Butter? Die kaufe ich dir ab.",
                "You settle on three small barrels. Nobody mentions the dragon again.", "Ihr einigt euch auf drei Fässchen. Vom Drachen redet keiner mehr.");
        plea(text, "harvest", "“The harvest is in! The barn is so full that the cat sleeps outside. People are asking whether there will be a feast.”",
                "„Die Ernte ist drin! Die Scheune ist so voll, dass die Katze draußen schläft. Die Leute fragen, ob es ein Fest gibt.“",
                "And what a feast!", "Und was für eins!",
                "For three days nobody works. It was worth every coin.", "Drei Tage lang arbeitet niemand. Es war jede Münze wert.",
                "A barrel for every table.", "Ein Fass für jeden Tisch.",
                "They sing until the night watchman joins in.", "Es wird gesungen, bis der Nachtwächter mitsingt.",
                "Those who feast don't sow.", "Wer feiert, der sät nicht.",
                "They go sowing. You can hear them think.", "Sie gehen säen. Man kann sie denken hören.");
        plea(text, "bread", "“Flour is getting expensive. Either bread costs more, or the loaves get smaller, or I have to start doing magic.”",
                "„Das Mehl wird teurer. Entweder kostet das Brot mehr, oder die Laibe werden kleiner, oder ich muss anfangen zu zaubern.“",
                "I'll pay the difference.", "Den Unterschied bezahle ich.",
                "Bread stays big and cheap. People haven't eaten this much in a long time.", "Das Brot bleibt groß und billig. So viel gegessen wurde lange nicht.",
                "Then it costs more.", "Dann kostet es eben mehr.",
                "The next morning the queue at the bakery is short and in a bad mood.", "Am nächsten Morgen ist die Schlange vor der Bäckerei kurz und schlecht gelaunt.",
                "Smaller loaves, and tell everyone honestly.", "Kleinere Laibe, und sag es allen ehrlich.",
                "The sign now reads: Smaller, but honest. People like that, more or less.", "Auf dem Schild steht jetzt: Kleiner, aber ehrlich. Das gefällt den Leuten, so halb.");
        plea(text, "school", "“Out of forty children here, three can read, and one of them reads everything backwards. All I need is a room and some chalk.”",
                "„Von vierzig Kindern können hier drei lesen, und eins davon liest alles rückwärts. Ich brauche nur eine Stube und Kreide.“",
                "You shall have both.", "Du bekommst beides.",
                "After a week your name is on every wall. Almost always spelled right.", "Nach einer Woche steht dein Name an jeder Hauswand. Fast immer richtig geschrieben.",
                "Start outside under the tree.", "Fangt draußen unter dem Baum an.",
                "No school when it rains. The children now watch the clouds very closely.", "Bei Regen fällt die Schule aus. Die Kinder beobachten jetzt sehr genau die Wolken.",
                "Those who plough need not read.", "Wer pflügt, muss nicht lesen.",
                "The three who can write it down.", "Die drei, die es können, schreiben sich das auf.");
        plea(text, "fire", "“Last night a chimney caught fire. Only the miller noticed, because his own snoring wakes him. We need a fire bell.”",
                "„Letzte Nacht hat ein Schornstein gebrannt. Gemerkt hat es nur der Müller, weil ihn sein eigenes Schnarchen weckt. Wir brauchen eine Feuerglocke.“",
                "Cast a bell.", "Gießt eine Glocke.",
                "It rings so loudly that the miller no longer sleeps at all.", "Sie läutet so laut, dass der Müller nun gar nicht mehr schläft.",
                "Put a bucket of water at every door.", "Stellt einen Eimer Wasser vor jede Tür.",
                "At night everyone stumbles over buckets now. But nothing burns down any more.", "Nachts stolpern jetzt alle über Eimer. Aber es brennt nichts mehr ab.",
                "The miller becomes night watchman.", "Der Müller wird Nachtwächter.",
                "He gets a hat and a horn and from now on snores on duty.", "Er bekommt einen Hut und ein Horn und schnarcht von nun an im Dienst.");
        plea(text, "pumpkin", "“Look at this pumpkin! It took four men to carry. I would like to name it after you.”",
                "„Seht Euch diesen Kürbis an! Vier Mann haben ihn getragen. Ich möchte ihn nach Euch benennen.“",
                "It is an honour.", "Es ist mir eine Ehre.",
                "The pumpkin now bears your name. You get to keep its little brother.", "Der Kürbis trägt jetzt deinen Namen. Seinen kleinen Bruder darfst du behalten.",
                "Make soup of it, for everyone.", "Macht Suppe daraus, für alle.",
                "It lasts two days. On the third nobody wants pumpkin any more.", "Sie reicht zwei Tage. Am dritten mag niemand mehr Kürbis.",
                "Name it after the cook.", "Nennt ihn nach dem Koch.",
                "The cook has to wipe his eyes for a moment. The onions, he says.", "Der Koch muss sich kurz die Augen wischen. Die Zwiebeln, sagt er.");
        plea(text, "cat", "“This is Mousefoot. She caught fourteen mice all by herself! Can you make her a knight?”",
                "„Das ist Mausebein. Sie hat vierzehn Mäuse gefangen, ganz allein! Könnt Ihr sie zum Ritter schlagen?“",
                "Kneel, Mousefoot!", "Knie nieder, Mausebein!",
                "The cat does not kneel. She is a knight now all the same, and the girl is bursting with pride.", "Die Katze kniet nicht. Ritterin ist sie jetzt trotzdem, und das Mädchen platzt fast vor Stolz.",
                "Cats can't be knights.", "Katzen können keine Ritter sein.",
                "The girl swallows. The cat memorises your face.", "Das Mädchen schluckt. Die Katze merkt sich dein Gesicht.",
                "She gets a fat fish.", "Sie bekommt einen dicken Fisch.",
                "Mousefoot accepts the payment.", "Mausebein nimmt die Bezahlung an.");
        plea(text, "bard", "“I'll sing you a song about your heroic deeds! Seventeen verses. Your nose is only mentioned three times.”",
                "„Ich singe Euch ein Lied über Eure Heldentaten! Siebzehn Strophen. Eure Nase kommt nur dreimal vor.“",
                "Sing!", "Sing!",
                "From verse nine half the hall sings along. From verse twelve so do you.", "Ab Strophe neun singt der halbe Saal mit. Ab Strophe zwölf auch du.",
                "Sing, but outside.", "Sing, aber draußen.",
                "Outside he sings louder.", "Draußen singt er lauter.",
                "I'll pay if you don't sing.", "Ich zahle, wenn du nicht singst.",
                "The best deal of his life. The hall applauds.", "Das beste Geschäft seines Lebens. Der Saal klatscht.");
        plea(text, "inventor", "“Wings of linen and goose feathers! I'll fly from the tower to the market. All I need is money. And a tower.”",
                "„Flügel aus Leinen und Gänsefedern! Damit fliege ich vom Turm bis zum Markt. Ich brauche nur noch Geld. Und einen Turm.“",
                "Take the money and the small tower.", "Nimm das Geld und den kleinen Turm.",
                "He runs off with the wings under his arm. Tomorrow is the big day.", "Er rennt los, die Flügel unter dem Arm. Morgen ist es so weit.",
                "Try it with a chicken first.", "Erst probierst du es mit einem Huhn.",
                "The chicken flies superbly. It could have done that without him.", "Das Huhn fliegt hervorragend. Das hätte es auch ohne ihn gekonnt.",
                "Out, before you break your neck!", "Raus, ehe du dir den Hals brichst!",
                "He leaves. Outside he looks up at the mill tower for a long time.", "Er geht. Vor der Tür schaut er lange zum Mühlenturm hinauf.");
        later(text, "inventor", 1, ".good", "The inventor flew! Four whole steps, then came the haystack. He sends you his spyglass as thanks.",
                "Der Erfinder ist geflogen! Ganze vier Schritte, dann kam der Heuhaufen. Zum Dank schickt er dir sein Fernrohr.");
        later(text, "inventor", 1, ".bad", "The inventor flew, mostly downwards. He is fine, the dung heap is not. The whole settlement laughed.",
                "Der Erfinder ist geflogen, vor allem nach unten. Ihm geht es gut, dem Misthaufen nicht. Die ganze Siedlung hat gelacht.");
        plea(text, "cousin", "“Don't you recognise me? It's me, Cunibert! The son of your great-uncle's brother. I live with you as of today.”",
                "„Erkennst du mich nicht? Ich bin's, Kunibert! Der Sohn vom Bruder deines Großonkels. Ich wohne ab heute bei dir.“",
                "Welcome to the family!", "Willkommen in der Familie!",
                "He eats. Then he keeps eating. Then he asks if there is more gravy.", "Er isst. Dann isst er weiter. Dann fragt er, ob es noch Soße gibt.",
                "What was my grandfather's name?", "Wie hieß denn mein Großvater?",
                "He turns red, then white, and then very fast.", "Er wird erst rot, dann weiß und dann sehr schnell.",
                "Relatives help in the kitchen here.", "Verwandte helfen bei mir in der Küche.",
                "He peels beetroots. Surprisingly well, in fact.", "Er schält Rüben. Überraschend gut sogar.");
        later(text, "cousin", 1, "", "Cousin Cunibert has left. So have your silver spoons.", "Vetter Kunibert ist abgereist. Deine silbernen Löffel auch.");
        plea(text, "map", "“Psst! A treasure map, from real robbers. I'd dig myself, but my back … A few coins, and it's yours.”",
                "„Pst! Eine Schatzkarte, von echten Räubern. Ich würde ja selbst graben, aber mein Rücken … Ein paar Münzen, und sie gehört Euch.“",
                "Sold.", "Gekauft.",
                "The map smells of fresh ink. Your people set off with shovels all the same.", "Die Karte riecht nach frischer Tinte. Deine Leute ziehen trotzdem mit Schaufeln los.",
                "You dig, I'll hold the map.", "Grab du, ich halte solange die Karte.",
                "He digs until evening. Then he admits he drew the map himself.", "Er gräbt bis zum Abend. Dann gibt er zu, dass er die Karte selbst gemalt hat.",
                "Not interested.", "Kein Interesse.",
                "He shrugs and sells it to your cook.", "Er zuckt mit den Schultern und verkauft sie deinem Koch.");
        later(text, "map", 1, ".good", "Your people dug at the spot on the map: a whole chest of coins!", "Deine Leute haben an der Stelle auf der Karte gegraben: eine ganze Kiste voll Münzen!");
        later(text, "map", 1, ".bad", "Your people dug at the spot on the map. They found a pair of old boots.", "Deine Leute haben an der Stelle auf der Karte gegraben. Gefunden haben sie ein Paar alte Stiefel.");
        plea(text, "rats", "“Rats! They're dancing on the flour. And outside there's a man with a flute who says he can help.”",
                "„Ratten! Sie tanzen auf dem Mehl. Und draußen steht ein Mann mit einer Flöte, der sagt, er kann helfen.“",
                "Fetch him, and pay him on time.", "Holt ihn, und bezahlt ihn pünktlich.",
                "The rats follow him out of town. Good thing you know the story.", "Die Ratten laufen ihm nach, aus der Stadt hinaus. Gut, dass du die Geschichte kennst.",
                "We'll get cats.", "Wir holen Katzen.",
                "There are no more rats now. There are a great many cats now.", "Ratten gibt es jetzt keine mehr. Katzen gibt es jetzt sehr viele.",
                "Promise him money. We'll see about paying.", "Versprecht ihm Geld. Mehr sehen wir dann.",
                "He plays, and the rats leave. Then he holds out his hand.", "Er spielt, und die Ratten ziehen ab. Dann hält er die Hand auf.");
        later(text, "rats", 3, "", "The piper never saw any money. Overnight all the rats came back and brought their relatives.",
                "Der Flötenspieler hat kein Geld gesehen. Über Nacht sind alle Ratten zurückgekommen und haben ihre Verwandten mitgebracht.");
        plea(text, "road", "“On the road you lose your money faster than at the market. Give me guards, and we share the profit.”",
                "„Auf der Straße wird man sein Geld schneller los als auf dem Markt. Gebt mir Wachen mit, dann teilen wir den Gewinn.“",
                "Four riders will go with you.", "Vier Reiter begleiten dich.",
                "A bow so deep that the hat falls off.", "Eine Verbeugung, so tief, dass der Hut herunterfällt.",
                "Money first, guards later.", "Erst das Geld, dann die Wachen.",
                "The coins are counted out. Very slowly.", "Die Münzen werden auf den Tisch gezählt. Sehr langsam.",
                "Take another road, then.", "Nimm doch eine andere Straße.",
                "There is no other road. You are just not told.", "Es gibt keine andere. Man sagt es dir nur nicht.");
        later(text, "road", 1, ".good", "The wagons arrived safely. Here is your share.", "Die Wagen sind heil angekommen. Hier ist dein Anteil.");
        later(text, "road", 1, ".bad", "Robbers were waiting on the road. Your riders chased them off, but one wagon lies in the ditch. Not much is left.",
                "Unterwegs warteten Räuber. Deine Reiter haben sie verjagt, aber ein Wagen liegt im Graben. Viel ist nicht übrig.");
        plea(text, "lost", "“My little one has been gone since this morning! He went to look for mushrooms and is wearing only one shoe.”",
                "„Mein Kleiner ist fort, seit heute früh! Er wollte Pilze suchen und hat nur einen Schuh an.“",
                "Everyone into the forest, now!", "Alle Mann in den Wald, sofort!",
                "You haven't finished speaking, and they are already running.", "Du hast noch nicht ausgeredet, da rennen sie schon.",
                "I'll search for him myself.", "Ich suche selbst mit.",
                "You take a torch, and the whole court goes with you.", "Du nimmst dir eine Fackel, und der ganze Hof geht mit.",
                "He'll come back.", "Er kommt schon wieder.",
                "He comes back in the evening. She has not forgotten what you said.", "Am Abend kommt er wieder. Vergessen hat sie dir das nicht.");
        for (int choice = 1; choice <= 2; choice++) {
            later(text, "lost", choice, "", "The little one is back! He was asleep in a hollow oak, his basket full of mushrooms. The nicest ones are for you.",
                    "Der Kleine ist wieder da! Er schlief in einer hohlen Eiche, den Korb voller Pilze. Die schönsten sind für dich.");
        }
        plea(text, "taxes", "“After your taxes I have exactly one chicken left. And it doesn't even lay.”",
                "„Nach Euren Steuern bleibt mir noch genau ein Huhn. Und das legt nicht einmal.“",
                "Today you pay nothing.", "Heute zahlst du nichts.",
                "The next day the chicken lays an egg. A coincidence, says the treasurer.", "Am nächsten Tag legt das Huhn ein Ei. Zufall, sagt der Kämmerer.",
                "The walls don't pay for themselves.", "Die Mauern bezahlen sich nicht von selbst.",
                "A look at the walls. A very long one.", "Ein Blick auf die Mauern. Ein sehr langer.",
                "I'll buy the chicken.", "Ich kaufe dir das Huhn ab.",
                "It has barely arrived in your yard when it lays three eggs.", "Kaum ist es bei dir im Hof, legt es drei Eier.");
        plea(text, "newcomers", "“The people from %s live next door to me now. They bake bread in the middle of the night! It smells so good that nobody sleeps any more.”",
                "„Die Leute aus %s wohnen jetzt neben mir. Die backen mitten in der Nacht Brot! Das riecht so gut, dass keiner mehr schläft.“",
                "Then eat together!", "Dann esst doch zusammen!",
                "Since then there has been a long table in the lane.", "Seitdem steht ein langer Tisch in der Gasse.",
                "No baking before sunrise.", "Gebacken wird erst bei Sonnenaufgang.",
                "Now everyone sleeps well. And dreams of bread.", "Jetzt schlafen alle gut. Und träumen von Brot.",
                "I want a loaf like that too.", "So ein Brot will ich auch.",
                "Six loaves, still warm. One had a bite missing when they arrived.", "Sechs Laibe, noch warm. Einer ist schon angebissen, als sie bei dir ankommen.");
        plea(text, "ghost", "“The castle of %s is haunted. Every night something rattles in the cellar, and in the morning there is cheese missing.”",
                "„In der Burg von %s spukt es. Jede Nacht klappert es im Keller, und am Morgen fehlt Käse.“",
                "I'll send someone down.", "Ich schicke jemanden hinunter.",
                "It was the old cook. Nobody had told him that the war is over.", "Es war der alte Koch. Dem hatte niemand gesagt, dass der Krieg vorbei ist.",
                "The ghost shall pay rent.", "Der Geist soll Miete zahlen.",
                "The next morning there are two bronze coins on the stairs. Nobody talks about it.", "Am nächsten Morgen liegen zwei Bronzemünzen auf der Treppe. Niemand redet darüber.",
                "Brick up the cellar.", "Mauert den Keller zu.",
                "Now there is knocking.", "Jetzt klopft es.");
        plea(text, "widow", "“%s was my husband. He stood in your front line and won't come home. I only want to know whether you still know his name.”",
                "„%s war mein Mann. Er stand in Eurer ersten Reihe und kommt nicht mehr heim. Ich will nur wissen, ob Ihr seinen Namen noch kennt.“",
                "I know it. You will be provided for.", "Ich kenne ihn. Für euch ist gesorgt.",
                "She nods. She takes the money for the children. You had already said the rest.", "Sie nickt. Das Geld nimmt sie für die Kinder. Das Wichtige hattest du schon gesagt.",
                "I know it. It is written in our book.", "Ich kenne ihn. Er steht in unserem Buch.",
                "She runs her finger along the line. Then she leaves, standing a little taller.", "Sie fährt mit dem Finger über die Zeile. Dann geht sie, ein Stück aufrechter.",
                "People die in war.", "Im Krieg sterben Leute.",
                "Nobody in the hall looks at you.", "Niemand im Saal sieht dich an.");
        plea(text, "secrets", "“I know something about one of your enemies' captains. Knowledge is cheap. But not free.”",
                "„Ich weiß etwas über einen Hauptmann Eurer Feinde. Wissen ist billig. Aber nicht umsonst.“",
                "Speak.", "Rede.",
                "A glance over the shoulder, then a whisper.", "Ein Blick über die Schulter, dann ein Flüstern.",
                "Talk, or you stay here.", "Du redest, oder du bleibst hier.",
                "The guest stays. And eats. After three days you let your prisoner go, it was getting expensive.", "Der Gast bleibt. Und isst. Nach drei Tagen lässt du ihn laufen, es wurde zu teuer.",
                "I don't pay traitors.", "Verräter bezahle ich nicht.",
                "Gone, as quietly as the arrival. Some in the hall nod.", "Fort, so leise wie gekommen. Im Saal nicken einige.");
    }

    private static void trials(WarLang.Text text) {
        trial(text, "hens", "The Chicken Thief", "Der Hühnerdieb",
                "“Four hens are gone! And he had feathers on his sleeve!”", "„Vier Hennen sind weg! Und er hatte Federn am Ärmel!“",
                "“I was mending a pillow. A pillow!”", "„Ich habe ein Kissen geflickt. Ein Kissen!“",
                "The watchman", "Ein Wächter",
                "“There was a shadow by the coop. Small, with four legs and a bushy tail.”", "„Am Stall war ein Schatten. Klein, mit vier Beinen und einem buschigen Schwanz.“",
                "The miller", "Der Müller",
                "“Something has been rumbling in my trap since this morning. I haven't looked yet.”", "„In meiner Falle hinterm Haus rumpelt seit heute früh etwas. Nachgesehen habe ich noch nicht.“",
                "Her brother", "Ihr Bruder",
                "“It was him! Quite sure! And he still owes me three bronze.”", "„Der war's! Ganz sicher! Und er schuldet mir außerdem noch drei Bronze.“",
                "There is a fox in the miller's trap. It is very full.", "In der Falle des Müllers sitzt ein Fuchs. Er ist sehr satt.");
        trial(text, "haystack", "The Burning Haystack", "Der brennende Heuhaufen",
                "“My hay is ashes! And she stood next to it with soot on her face!”", "„Mein Heu ist Asche! Und sie stand daneben, mit Ruß im Gesicht!“",
                "“Soot on my face? I'm a smith! I was trying to put it out!”", "„Ruß im Gesicht? Ich bin Schmiedin! Ich wollte löschen!“",
                "The shepherd", "Der Hirte",
                "“That was lightning. No rain, just this one bolt. My sheep are still trembling.”", "„Das war ein Blitz. Kein Regen, nur dieser eine Blitz. Meine Schafe zittern heute noch.“",
                "The innkeeper", "Die Wirtin",
                "“She ran past me with two buckets. They were full, my shoes are wet.”", "„Sie kam mit zwei Eimern an mir vorbeigerannt. Die waren voll, ich habe nasse Schuhe.“",
                "His farmhand", "Sein Knecht",
                "“It was her. Says the farmer. And the farmer pays me.”", "„Sie war's. Sagt der Bauer. Und der Bauer bezahlt mich.“",
                "The post beside the haystack is split from top to bottom: lightning. The farmer apologises with a ham.", "Der Pfosten neben dem Heuhaufen ist von oben bis unten gespalten: ein Blitz. Der Bauer entschuldigt sich mit einem Schinken.");
        trial(text, "scales", "The False Weights", "Die falschen Gewichte",
                "“A pound of flour from him weighs as much as a sparrow! He cheats us all!”", "„Ein Pfund Mehl wiegt bei ihm so viel wie ein Spatz! Er betrügt uns alle!“",
                "“My weights are honest! I have them from my father!”", "„Meine Gewichte sind ehrlich! Ich habe sie von meinem Vater!“",
                "The smith", "Der Schmied",
                "“I once held one of them. Hollow inside. Clean work, I must say.”", "„Eins davon hatte ich mal in der Hand. Innen hohl. Saubere Arbeit, muss ich sagen.“",
                "The baker", "Die Bäckerin",
                "“I always weigh again. With him there's a spoonful missing every time.”", "„Ich wiege immer nach. Bei ihm fehlt jedes Mal ein Löffel voll.“",
                "His cousin", "Sein Vetter",
                "“The most honest man in the world! He's lending me money next week.”", "„Der ehrlichste Mann der Welt! Er leiht mir nächste Woche Geld.“",
                "Under the counter there are two sets of weights: one for buying and one for selling.", "Unter der Theke liegen zwei Sätze Gewichte: einer zum Kaufen und einer zum Verkaufen.");
        trial(text, "deer", "The Deer in the Forest", "Das Reh im Wald",
                "“He shot a deer in your forest. I found the bow!”", "„Er hat in Eurem Wald ein Reh geschossen. Den Bogen habe ich gefunden!“",
                "“Yes, it was me. My children had eaten nothing for three days.”", "„Ja, ich war es. Meine Kinder hatten seit drei Tagen nichts im Bauch.“",
                "The neighbour", "Die Nachbarin",
                "“Five children. Yesterday the smallest was chewing on a leather strap.”", "„Fünf Kinder. Das kleinste hat gestern auf einem Lederriemen gekaut.“",
                "The innkeeper", "Der Wirt",
                "“I wanted to buy the meat from him. For good money! He wouldn't part with any.”", "„Ich wollte ihm das Fleisch abkaufen. Für gutes Geld! Er hat nichts hergegeben.“",
                "The butcher", "Der Metzger",
                "“Lock him up! I'm the only one here who sells venison!”", "„Sperrt ihn ein! Wild verkaufe hier nur ich!“",
                "He told the truth. All that is left of the deer is a pot of soup, and it stands between five empty bowls.", "Er hat die Wahrheit gesagt. Vom Reh ist nur ein Topf Suppe übrig, und der steht zwischen fünf leeren Schüsseln.");
        trial(text, "ring", "The Missing Ring", "Der verschwundene Ring",
                "“My ring lay on the windowsill. Then my maid cleaned, and it was gone!”", "„Mein Ring lag auf der Fensterbank. Dann hat meine Magd geputzt, und er war fort!“",
                "“I never touched it. I always clean around it.”", "„Ich habe ihn nicht angerührt. Ich putze immer drum herum.“",
                "The gardener", "Der Gärtner",
                "“The window was open. And a magpie lives in the tree outside. A cheeky beast.”", "„Das Fenster stand offen. Und im Baum davor wohnt eine Elster. Ein freches Biest.“",
                "A girl", "Ein Mädchen",
                "“I saw something glitter! Right at the top of the tree!”", "„Ich habe was glitzern gesehen! Ganz oben im Baum!“",
                "The cook", "Die Köchin",
                "“Of course it was her. Last week she ate my pudding.”", "„Natürlich war sie es. Sie hat letzte Woche meinen Pudding gegessen.“",
                "In the magpie's nest lie the ring, two buttons and a fork from your own kitchen.", "Im Nest der Elster liegen der Ring, zwei Knöpfe und eine Gabel aus deiner eigenen Küche.");
        trial(text, "brawl", "The Bump", "Die Beule",
                "“He hit me over the head with a mug! For no reason! Look at this bump!”", "„Er hat mir einen Krug über den Kopf gezogen! Ohne Grund! Seht Euch die Beule an!“",
                "“I did shout at him. But I never touched the mug.”", "„Angeschrien habe ich ihn. Aber den Krug habe ich nicht angefasst.“",
                "The innkeeper", "Die Wirtin",
                "“The shelf has been crooked for ages. And he banged his fist on the table so hard that everything shook.”", "„Das Regal hängt schon lange schief. Und er hat mit der Faust auf den Tisch gehauen, dass alles wackelte.“",
                "The minstrel", "Der Spielmann",
                "“I saw the mug fly. From top to bottom, come to think of it.”", "„Ich sah den Krug fliegen. Von oben nach unten, wenn ich es recht bedenke.“",
                "His drinking companion", "Sein Trinkbruder",
                "“I saw it all! Well, heard it. I was lying under the table.”", "„Ich hab's genau gesehen! Also, gehört. Ich lag unter dem Tisch.“",
                "The mug fell off the shelf. The innkeeper has nailed it down now.", "Der Krug ist vom Regal gefallen. Die Wirtin hat es jetzt angenagelt.");
        trial(text, "stone", "The Boundary Stone", "Der Grenzstein",
                "“The stone between our fields has wandered. Into my field!”", "„Der Stein zwischen unseren Feldern ist gewandert. In mein Feld hinein!“",
                "“Stones don't wander. It has stood there since my grandfather's time.”", "„Steine wandern nicht. Der steht da, seit mein Großvater lebte.“",
                "The mason", "Der Steinmetz",
                "“Moss grows on the weather side. On this stone it grows on the wrong one.”", "„Moos wächst auf der Wetterseite. An diesem Stein wächst es auf der falschen.“",
                "The shepherdess", "Die Hirtin",
                "“The night before last someone was ploughing there with oxen. In the middle of the night! Who does that?”", "„Vorgestern hat da jemand mit Ochsen gepflügt. Mitten in der Nacht! Wer macht denn so was?“",
                "Her son", "Ihr Sohn",
                "“Mother would never do that. And I'm to say that I thought of that myself.”", "„Mutter würde das nie tun. Und ich soll sagen, dass ich mir das selbst ausgedacht habe.“",
                "Three steps further on the old hole is found under the grass. The stone fits exactly.", "Drei Schritte weiter findet man unter dem Gras das alte Loch. Der Stein passt genau hinein.");
        trial(text, "coins", "The Soft Coin", "Die weiche Münze",
                "“She paid with this coin. Lead! It went soft in the soup!”", "„Mit dieser Münze hat sie bezahlt. Blei! In der Suppe ist sie weich geworden!“",
                "“I got it as change myself! I thought it was real.”", "„Ich habe sie selbst herausbekommen! Ich dachte, sie wäre echt.“",
                "The scribe", "Der Schreiber",
                "“There were four coins like that in the tax chest today. All from the tavern.”", "„Heute lagen vier solche Münzen in der Steuerkiste. Alle aus dem Wirtshaus.“",
                "The fisherwoman", "Die Fischerin",
                "“The innkeeper gave me one of those yesterday too. I use it as a sinker now.”", "„Mir hat der Wirt gestern auch so eine gegeben. Ich nehme sie jetzt als Senkblei.“",
                "His cook", "Sein Koch",
                "“My master is honesty itself! Otherwise someone else will cook tomorrow, he said.”", "„Mein Herr ist die Ehrlichkeit selbst! Sonst kocht morgen ein anderer, hat er gesagt.“",
                "Under the innkeeper's counter there is a crucible of molten lead. He turns very pale.", "Unter dem Tresen des Wirts steht ein Tiegel mit geschmolzenem Blei. Er wird sehr blass.");
        trial(text, "horse", "The Brown Horse", "Das braune Pferd",
                "“My brown horse is in his stable! My horse, my saddle, my brand!”", "„Mein Brauner steht in seinem Stall! Mein Pferd, mein Sattel, mein Brandzeichen!“",
                "“Bought! At the market, from a man with an eye patch!”", "„Gekauft! Auf dem Markt, von einem Mann mit einer Augenklappe!“",
                "The smith", "Der Schmied",
                "“He ordered four new horseshoes. The day before the horse disappeared.”", "„Vier neue Hufeisen hat er bestellt. Am Tag, bevor das Pferd verschwand.“",
                "The market woman", "Die Marktfrau",
                "“A man with an eye patch? I know everyone at the market. There was no such man.”", "„Ein Mann mit Augenklappe? Ich kenne jeden auf dem Markt. So einer war nicht da.“",
                "His brother-in-law", "Sein Schwager",
                "“Yes, with an eye patch! Left. No, right. He only just explained it to me.”", "„Doch, mit Augenklappe! Links. Nein, rechts. Er hat es mir vorhin erst erklärt.“",
                "There is an eye patch in his chest. It fits him.", "In seiner Truhe liegt eine Augenklappe. Sie passt ihm.");
        trial(text, "soup", "The Salty Soup", "Die versalzene Suppe",
                "“Someone tipped a whole sack of salt into my cauldron! And she laughed!”", "„Jemand hat mir einen ganzen Sack Salz in den Kessel gekippt! Und sie hat gelacht!“",
                "“I laughed because it was funny. That's not forbidden!”", "„Gelacht habe ich, weil es lustig war. Das ist nicht verboten!“",
                "A boy", "Ein Junge",
                "“It was the goat. I wasn't supposed to say, it's our goat.”", "„Das war die Ziege. Ich durfte es nicht sagen, es ist unsere Ziege.“",
                "A guest", "Ein Gast",
                "“She sat with us at the front all evening. You could hear her, after all.”", "„Sie saß den ganzen Abend vorn bei uns. Man hat sie ja gehört.“",
                "The other baker", "Der andere Bäcker",
                "“Surely it was her! Once she's gone, I'm the only baker here.”", "„Bestimmt war sie es! Wenn sie fort ist, backe hier nur noch ich.“",
                "There are bite marks on the salt sack. The goat has made a full confession.", "Am Salzsack sind Bissspuren. Die Ziege ist voll geständig.");

        String[][] results = {
                {"innocent.0", "Someone who did nothing was punished. You give the money back.", "Bestraft wurde jemand, der nichts getan hat. Das Geld gibst du zurück."},
                {"innocent.1", "Someone innocent sat in the dungeon. People won't forget that quickly.", "Jemand saß unschuldig im Kerker. Das vergessen dir die Leute nicht so schnell."},
                {"innocent.2", "Forgiven for something that never happened. A puzzled thank you.", "Verziehen für etwas, das nie geschehen ist. Man bedankt sich, etwas ratlos."},
                {"innocent.3", "You judged rightly. The hall applauds.", "Du hast richtig geurteilt. Der Saal klatscht."},
                {"guilty.0", "The fine hurts, and so it should. That was just, people say.", "Die Buße tut weh, und das soll sie auch. Das war gerecht, sagen die Leute."},
                {"guilty.1", "Three days of bread and water. That was just, people say.", "Drei Tage Wasser und Brot. Das war gerecht, sagen die Leute."},
                {"guilty.2", "You show mercy. Some find that great, others find it cheap.", "Du lässt Gnade walten. Manche finden das groß, manche finden es zu billig."},
                {"guilty.3", "Acquitted, although guilty. There is grumbling in the hall.", "Freigesprochen, trotz der Schuld. Im Saal wird gemurrt."},
                {"need.0", "He pays with what he has. It isn't much.", "Er zahlt mit dem, was er hat. Viel ist es nicht."},
                {"need.1", "He goes to the dungeon, and his children wait. Nobody in the hall says a word.", "Er geht in den Kerker, und seine Kinder warten. Niemand im Saal sagt ein Wort."},
                {"need.2", "You send him home with a sack of flour. Some in the hall have something in their eye.", "Du schickst ihn heim, mit einem Sack Mehl. Im Saal hat mancher etwas im Auge."},
                {"need.3", "“But it was me”, he says, confused. The forester shakes his head.", "„Ich war es doch“, sagt er verwirrt. Der Förster schüttelt den Kopf."}};
        for (String[] result : results) {
            text.add("court.kingdomsatwar.verdict." + result[0], result[1], result[2]);
        }
    }

    private static void herald(WarLang.Text text) {
        text.add("court.kingdomsatwar.herald", "Herald %s", "Herold %s");
        text.add("court.kingdomsatwar.herald.says", "Herald %1$s: %2$s", "Herold %1$s: %2$s");
        text.add("court.kingdomsatwar.herald.hear", "Hear ye, hear ye, people of %s!", "Hört, hört, ihr Leute von %s!");
        text.add("court.kingdomsatwar.herald.deed.victory", "%1$s has beaten %2$s on the battlefield!", "%1$s hat %2$s auf dem Schlachtfeld geschlagen!");
        text.add("court.kingdomsatwar.herald.deed.castle", "%1$s has taken the castle of %2$s! A new banner flies from its towers!", "%1$s hat die Burg von %2$s eingenommen! Auf den Türmen weht ein neues Banner!");
        text.add("court.kingdomsatwar.herald.deed.rebuilt", "%1$s has rebuilt the village of %2$s, house by house!", "%1$s hat das Dorf %2$s wieder aufgebaut, Haus für Haus!");
        text.add("court.kingdomsatwar.herald.deed.refuge", "%1$s gave the people of %2$s a roof when they had none left!", "%1$s hat den Leuten aus %2$s ein Dach gegeben, als sie keins mehr hatten!");
        text.add("court.kingdomsatwar.herald.deed.beast", "%1$s has defeated %2$s! Yes, really! I have seen the claw marks!", "%1$s hat %2$s besiegt! Ja, wirklich! Ich habe die Kratzspuren gesehen!");
        text.add("court.kingdomsatwar.herald.deed.crown", "%1$s wears the crown of %2$s!", "%1$s trägt die Krone von %2$s!");
        text.add("court.kingdomsatwar.herald.end.1", "A cheer for %s!", "Ein Hoch auf %s!");
        text.add("court.kingdomsatwar.herald.end.2", "And now all together for %s: Hurrah! Hurrah! Hurrah!", "Und jetzt alle zusammen für %s: Hoch! Hoch! Hoch!");
        text.add("court.kingdomsatwar.herald.end.3", "Three cheers for %s!", "Dreimal hoch für %s!");
        text.add("court.kingdomsatwar.herald.end.4", "Long live %s! And spread the word, loudly!", "Es lebe %s! Und erzählt es weiter, aber laut!");
        text.add("court.kingdomsatwar.herald.talk.1", "%s: My voice is all I own.", "%s: Meine Stimme ist mein ganzes Vermögen.");
        text.add("court.kingdomsatwar.herald.talk.2", "%s: Three villages today. And all of them uphill.", "%s: Drei Dörfer heute. Und alle liegen bergauf.");
        text.add("court.kingdomsatwar.herald.talk.3", "%s: Do carry on. I'm paid per heroic deed.", "%s: Macht ruhig weiter so. Ich werde pro Heldentat bezahlt.");
        text.add("court.kingdomsatwar.herald.town", "Your people are proud of you. (Mood %s)", "Deine Leute sind stolz auf dich. (Stimmung %s)");
        text.add("court.kingdomsatwar.herald.village", "They know you here now: the traders sell to you %s %% cheaper.", "Hier kennt man dich jetzt: Die Händler geben dir %s %% Rabatt.");
    }
}
