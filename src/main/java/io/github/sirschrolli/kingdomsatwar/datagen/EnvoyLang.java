package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Verhandeln (3.0.2): der Gesandte, sein Fenster, Verträge, Gefangene, Ehrenwort und weiße Fahne. */
final class EnvoyLang {
    private EnvoyLang() {}

    static void register(HeroLang.Text text) {
        // Gesandter, Ehrenwort, Urkunde
        text.add("entity.kingdomsatwar.realm_envoy", "Envoy", "Gesandter");
        text.add("entity.kingdomsatwar.realm_envoy.named", "Envoy of %s", "Gesandter von %s");
        text.add("item.kingdomsatwar.parole", "Parole", "Ehrenwort");
        text.add("item.kingdomsatwar.parole.named", "Parole of %s %s", "Ehrenwort von %s %s");
        text.add("item.kingdomsatwar.parole.lore", "Exchange it with the envoy of his realm for one of your own men – or demand a ransom",
                "Beim Gesandten seines Reichs gegen einen eigenen Gefangenen tauschen – oder Lösegeld fordern");
        text.add("item.kingdomsatwar.charter", "Charter", "Urkunde");
        text.add("lore.kingdomsatwar.charter.1", "Sealed with the arms of a realm", "Gesiegelt mit dem Wappen eines Reichs");
        text.add("realm.kingdomsatwar.discover.envoy", "Whoever wants to negotiate comes to the court under a white flag (a plain white banner).",
                "Wer verhandeln will, kommt mit einer weißen Fahne (einem weißen Banner) an den Hof.");
        for (String[] rank : new String[][] {{"knight", "Sir", "Ritter"}, {"captain", "Captain", "Hauptmann"}, {"footman", "Footman", "Fußknecht"},
                {"archer", "Archer", "Bogenschütze"}, {"crossbowman", "Crossbowman", "Armbrustschütze"}, {"lord", "Lord", "Herrscher"}}) {
            text.add("diplomacy.kingdomsatwar.rank." + rank[0], rank[1], rank[2]);
        }

        // Ereignisse
        text.add("diplomacy.kingdomsatwar.oathbreaker", "Oathbreaker! You broke the truce – %s will not negotiate with you for three days.",
                "Wortbruch! Du hast die Waffenruhe gebrochen – %s verhandelt drei Tage lang nicht mit dir.");
        text.add("diplomacy.kingdomsatwar.void", "War! Your treaties with %s are void.", "Krieg! Deine Verträge mit %s sind nichtig.");
        text.add("diplomacy.kingdomsatwar.treachery", "Treachery under the white flag! %s will not honour your flag for a day and will not negotiate for three.",
                "Verrat unter der weißen Fahne! %s achtet deine Fahne einen Tag lang nicht und verhandelt drei Tage nicht mit dir.");
        text.add("diplomacy.kingdomsatwar.envoy_attacked", "You attacked the envoy of %s – that means war, and three days without talks.",
                "Du hast den Gesandten von %s angegriffen – das heißt Krieg und drei Tage ohne Verhandlung.");
        text.add("diplomacy.kingdomsatwar.captured", "%s was taken prisoner by %s – their envoy can tell you how to free him.",
                "%s ist in die Gefangenschaft von %s geraten – beim Gesandten des Reichs kannst du ihn auslösen.");
        text.add("diplomacy.kingdomsatwar.yields", "%s of %s yields and gives you his word of honour.",
                "%s von %s ergibt sich und gibt dir sein Ehrenwort.");
        text.add("diplomacy.kingdomsatwar.aid_leaves", "The men of %s march home.", "Die Waffenhilfe von %s zieht heim.");

        // Zeiten
        text.add("diplomacy.kingdomsatwar.day", "%s day", "%s Tag");
        text.add("diplomacy.kingdomsatwar.days", "%s days", "%s Tagen");
        text.add("diplomacy.kingdomsatwar.minutes", "%s min.", "%s Min.");

        // Zeilen zu den Angeboten
        text.add("diplomacy.kingdomsatwar.note.refuses", "The realm will not talk to you – not for %s", "Das Reich verhandelt nicht mit dir – erst in %s");
        text.add("diplomacy.kingdomsatwar.note.submit", "Beaten, it pays you %s a day", "Geschlagen, zahlt es dir %s am Tag");
        text.add("diplomacy.kingdomsatwar.note.tribute_wait", "Nothing yet – the next in %s", "Noch nichts – der nächste in %s");
        text.add("diplomacy.kingdomsatwar.note.trade_first", "Only after a trade treaty", "Erst nach einem Handelsvertrag");
        text.add("diplomacy.kingdomsatwar.note.alliance_wait", "Trade a while first – in %s", "Erst eine Weile Handel treiben – in %s");
        text.add("diplomacy.kingdomsatwar.note.aid_wait", "The men are still away – in %s", "Die Männer sind noch fort – in %s");
        text.add("diplomacy.kingdomsatwar.note.aid", "%s warriors for a day", "%s Krieger für einen Tag");
        text.add("diplomacy.kingdomsatwar.note.exchange", "%s × parole for your own men", "%s × Ehrenwort gegen eigene Leute");
        text.add("diplomacy.kingdomsatwar.note.ransom", "for %s paroles", "für %s Ehrenworte");
        text.add("diplomacy.kingdomsatwar.note.buyback", "%s in captivity – first %s", "%s in Haft – zuerst %s");
        text.add("diplomacy.kingdomsatwar.note.poor", "Not enough money (%s)", "Zu wenig Geld (%s)");
        text.add("diplomacy.kingdomsatwar.note.unavailable", "Not possible right now", "Geht gerade nicht");

        // Antworten
        text.add("diplomacy.kingdomsatwar.done.peace", "Peace with %s!", "Frieden mit %s!");
        text.add("diplomacy.kingdomsatwar.done.submit", "%s submits and pays you tribute.", "%s unterwirft sich und zahlt dir Tribut.");
        text.add("diplomacy.kingdomsatwar.done.tribute", "Tribute: %s for %s days", "Tribut: %s für %s Tage");
        text.add("diplomacy.kingdomsatwar.done.trade", "Trade treaty with %s (%s%%)", "Handelsvertrag mit %s (%s %%)");
        text.add("diplomacy.kingdomsatwar.done.alliance", "Alliance with %s (%s%%)!", "Bündnis mit %s (%s %%)!");
        text.add("diplomacy.kingdomsatwar.done.aid", "%s warriors of %s follow you", "%s Krieger von %s folgen dir");
        text.add("diplomacy.kingdomsatwar.done.exchange", "%s of your men are free again", "%s deiner Leute sind wieder frei");
        text.add("diplomacy.kingdomsatwar.done.ransom", "Ransom for %s: %s", "Lösegeld für %s: %s");
        text.add("diplomacy.kingdomsatwar.done.buyback", "%s is free again", "%s ist wieder frei");

        // das Fenster
        text.add("gui.kingdomsatwar.envoy.title", "Envoy", "Gesandter");
        text.add("gui.kingdomsatwar.envoy.title.realm", "Envoy of %s", "Gesandter von %s");
        text.add("gui.kingdomsatwar.envoy.ruler", "Sent by %s", "Dort herrscht %s");
        text.add("gui.kingdomsatwar.envoy.receive", "You receive %s", "Du erhältst %s");
        text.add("gui.kingdomsatwar.envoy.prisoners", "Captives: %s · Paroles: %s", "In Haft: %s · Ehrenworte: %s");
        text.add("gui.kingdomsatwar.envoy.nothing", "The court has lost its ruler – there is no one left to negotiate with.",
                "Der Hof hat keinen Herrscher mehr – es gibt niemanden, mit dem man verhandeln könnte.");
        text.add("gui.kingdomsatwar.envoy.standing.war", "War", "Krieg");
        text.add("gui.kingdomsatwar.envoy.standing.peace", "Peace", "Frieden");
        text.add("gui.kingdomsatwar.envoy.standing.trade", "Trade treaty", "Handelsvertrag");
        text.add("gui.kingdomsatwar.envoy.standing.alliance", "Alliance", "Bündnis");
        text.add("gui.kingdomsatwar.envoy.standing.conquered", "Conquered", "Erobert");
        text.add("gui.kingdomsatwar.envoy.situation.war", "War – %s%% of its garrison fallen", "Krieg – %s %% der Besatzung gefallen");
        text.add("gui.kingdomsatwar.envoy.situation.peace", "At peace", "Ihr lebt in Frieden");
        text.add("gui.kingdomsatwar.envoy.situation.trade", "Trade treaty – 10% cheaper in its villages", "Handelsvertrag – 10 % günstiger in seinen Dörfern");
        text.add("gui.kingdomsatwar.envoy.situation.alliance", "Alliance – 15% cheaper, its warriors stand by you",
                "Bündnis – 15 % günstiger, seine Krieger stehen dir bei");
        text.add("gui.kingdomsatwar.envoy.situation.conquered", "Conquered", "Erobert");
        text.add("gui.kingdomsatwar.envoy.situation.tributary", "pays you tribute", "zahlt dir Tribut");
        String[][] offers = {
                {"peace", "Make peace", "Frieden schließen", "Pay", "Zahlen",
                        "End the war against blood money – the more warriors the realm has lost, the less. For three days the truce holds: whoever breaks it is an oathbreaker.",
                        "Den Krieg gegen Sühnegeld beenden – je mehr Krieger das Reich verloren hat, desto weniger. Drei Tage gilt die Waffenruhe: Wer sie bricht, ist wortbrüchig."},
                {"submit", "Accept submission", "Unterwerfung annehmen", "Accept", "Annehmen",
                        "The beaten realm makes peace and pays you tribute every day (to be collected from its envoy).",
                        "Das geschlagene Reich schließt Frieden und zahlt dir jeden Tag Tribut (beim Gesandten abzuholen)."},
                {"tribute", "Tribute", "Tribut", "Collect", "Abholen",
                        "What the realm owes you – at most seven days pile up.", "Was das Reich dir schuldet – höchstens sieben Tage sammeln sich an."},
                {"trade", "Trade treaty", "Handelsvertrag", "Pay", "Zahlen",
                        "10% cheaper in all villages of the realm, and its warriors let you pass.",
                        "10 % günstiger in allen Dörfern des Reichs, und seine Krieger lassen dich ziehen."},
                {"alliance", "Alliance", "Bündnis", "Pay", "Zahlen",
                        "15% cheaper; its warriors fight whoever attacks you in their land, and every three days it sends you men for a day.",
                        "15 % günstiger; seine Krieger kämpfen gegen jeden, der dich in ihrem Land angreift, und alle drei Tage schickt es dir für einen Tag Waffenhilfe."},
                {"aid", "Armed aid", "Waffenhilfe", "Call", "Rufen",
                        "A few warriors of the realm follow you for a day and fight at your side.",
                        "Ein paar Krieger des Reichs folgen dir einen Tag lang und kämpfen an deiner Seite."},
                {"exchange", "Exchange prisoners", "Gefangene austauschen", "Exchange", "Tauschen",
                        "One parole of its knights for each of your men in its captivity.",
                        "Je ein Ehrenwort seiner Ritter gegen einen deiner Leute in seiner Haft."},
                {"ransom", "Demand ransom", "Lösegeld fordern", "Demand", "Fordern",
                        "The realm buys back the word of its knights.", "Das Reich löst das Wort seiner Ritter aus."},
                {"buyback", "Buy free", "Freikaufen", "Pay", "Zahlen",
                        "Buy one of your men out of captivity – he returns with everything he was.",
                        "Einen deiner Leute aus der Haft freikaufen – er kehrt mit allem zurück, was er war."},
        };
        for (String[] o : offers) {
            text.add("gui.kingdomsatwar.envoy.offer." + o[0], o[1], o[2]);
            text.add("gui.kingdomsatwar.envoy.do." + o[0], o[3], o[4]);
            text.add("gui.kingdomsatwar.envoy.offer." + o[0] + ".desc", o[5], o[6]);
        }
    }
}
