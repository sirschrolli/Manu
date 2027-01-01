package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Verwalten eroberter Burgen: Statthalter, Steuern, Burgkasse, Burgmannen, Aufstand und Verrat (seit 2.0, Teil 10). */
final class HoldingLang {
    private HoldingLang() {}

    private static void steward(WarLang.Text text, String id, String en, String enFemale, String de, String deFemale, String proEn, String proDe, String conEn, String conDe, String shortProEn, String shortProDe,
            String shortConEn, String shortConDe) {
        if (!en.isEmpty()) {
            text.add("steward.kingdomsatwar." + id + ".male", en + " %s", de + " %s");
            text.add("steward.kingdomsatwar." + id + ".female", enFemale + " %s", deFemale + " %s");
        }
        text.add("steward.kingdomsatwar." + id + ".pro", proEn, proDe);
        text.add("steward.kingdomsatwar." + id + ".con", conEn, conDe);
        text.add("steward.kingdomsatwar." + id + ".short_pro", shortProEn, shortProDe);
        text.add("steward.kingdomsatwar." + id + ".short_con", shortConEn, shortConDe);
    }

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.castle_steward", "Steward", "Statthalter");
        text.add("entity.kingdomsatwar.castle_insurgent", "Rebellious Peasant", "Aufständischer Bauer");

        steward(text, "merchant", "Merchant", "Merchant", "Kaufmann", "Kauffrau", "Gets much more out of the land.", "Holt viel mehr Geld aus dem Land.",
                "The people feel it (mood −1 a day).", "Das spüren die Leute (Stimmung −1 am Tag).", "Much more money", "Viel mehr Geld", "Mood −1", "Stimmung −1");
        steward(text, "knight", "Sir", "Dame", "Ritter", "Ritterin", "12 instead of 8 guards at half pay, uprisings are rare.", "12 statt 8 Burgmannen für halben Sold, selten ein Aufstand.",
                "Strict with everyone (mood −1 a day).", "Streng mit allen (Stimmung −1 am Tag).", "12 guards, half pay", "12 Mann, halber Sold", "Mood −1", "Stimmung −1");
        steward(text, "elder", "Village Elder", "Village Elder", "Dorfältester", "Dorfälteste", "The people love him: mood +3 a day.", "Die Leute mögen ihren Ältesten: Stimmung +3 am Tag.",
                "Turns a blind eye: a fifth less money.", "Drückt ein Auge zu: ein Fünftel weniger Geld.", "Mood +3", "Stimmung +3", "A fifth less money", "Ein Fünftel weniger Geld");
        steward(text, "builder", "Master Builder", "Master Builder", "Baumeister", "Baumeisterin", "Repairs the walls every day, free of charge.", "Bessert jeden Tag umsonst die Mauern aus.",
                "No head for money or people.", "Kein Händchen für Geld und Leute.", "Walls repaired for free", "Mauern umsonst geflickt", "No other talents", "Sonst keine Gaben");
        steward(text, "lord", "", "", "", "", "Knows the land: most money, four guards for free.", "Kennt das Land: am meisten Geld, vier Mann umsonst.",
                "Once ruled here alone. Will that oath hold?", "Herrschte hier einst selbst. Ob der Schwur hält?", "Most money, 4 guards free", "Am meisten Geld, 4 Mann frei", "But loyal?", "Aber auch treu?");

        // das Burgfenster
        text.add("gui.kingdomsatwar.holding.title", "Your castle", "Deine Burg");
        text.add("gui.kingdomsatwar.holding.of", "Castle of %s", "Burg von %s");
        text.add("gui.kingdomsatwar.holding.state.held", "your castle", "deine Burg");
        text.add("gui.kingdomsatwar.holding.state.vacant", "no steward", "kein Statthalter");
        text.add("gui.kingdomsatwar.holding.state.revolt", "uprising!", "Aufstand!");
        text.add("gui.kingdomsatwar.holding.choose", "Who shall govern this castle for you?", "Wer soll diese Burg für dich verwalten?");
        text.add("gui.kingdomsatwar.holding.mood", "Mood", "Stimmung");
        text.add("gui.kingdomsatwar.holding.mood.day", "%1$s (%2$s a day)", "%1$s (%2$s am Tag)");
        text.add("gui.kingdomsatwar.holding.tax", "Taxes", "Steuern");
        text.add("gui.kingdomsatwar.holding.tax.tip", "%1$s taxes: mood %2$s a day", "Steuern „%1$s“: Stimmung %2$s am Tag");
        text.add("gui.kingdomsatwar.holding.danger", "⚠ %s %% uprising", "⚠ %s %% Aufstand");
        text.add("gui.kingdomsatwar.holding.coffers", "+%1$s a day, costs %2$s", "+%1$s am Tag, kostet %2$s");
        text.add("gui.kingdomsatwar.holding.take", "Take", "Nehmen");
        text.add("gui.kingdomsatwar.holding.guards", "Guards: %1$s of %2$s", "Burgmannen: %1$s von %2$s");
        text.add("gui.kingdomsatwar.holding.guards.pay", "1 bronze each a day", "Je 1 Bronze am Tag");
        text.add("gui.kingdomsatwar.holding.guards.coming", "%s still on their way", "%s noch unterwegs");
        text.add("gui.kingdomsatwar.holding.guards.tip", "Another guard: 1 silver earnest money, then 1 bronze a day. They keep uprisings small.",
                "Noch ein Burgmann: 1 Silber Handgeld, dann 1 Bronze am Tag. Burgmannen machen Aufstände seltener.");
        text.add("gui.kingdomsatwar.holding.feast", "Feast", "Fest");
        text.add("gui.kingdomsatwar.holding.feast.tip", "Roast, ale and music for everyone: %s, mood +12", "Braten, Bier und Musik für alle: %s, Stimmung +12");
        text.add("gui.kingdomsatwar.holding.feast.wait", "They are still full. Again in %s days.", "Sie sind noch satt. In %s Tagen wieder.");
        text.add("gui.kingdomsatwar.holding.bread", "Bread", "Brot");
        text.add("gui.kingdomsatwar.holding.bread.tip", "Hand out 16 loaves from your pockets: mood +6", "Verteile 16 Brote aus deinen Taschen: Stimmung +6");
        text.add("gui.kingdomsatwar.holding.bread.done", "You have already handed out bread today.", "Heute hast du schon Brot verteilt.");
        text.add("gui.kingdomsatwar.holding.mend", "Walls", "Mauern");
        text.add("gui.kingdomsatwar.holding.mend.tip", "Have the walls repaired: %1$s blocks for %2$s", "Lass die Mauern ausbessern: %1$s Blöcke für %2$s");
        text.add("gui.kingdomsatwar.holding.mend.whole", "The walls are in good repair.", "Die Mauern sind heil.");
        text.add("gui.kingdomsatwar.holding.dismiss", "Dismiss", "Entlassen");
        text.add("gui.kingdomsatwar.holding.revolt", "The people have risen!", "Die Leute haben sich erhoben!");
        text.add("gui.kingdomsatwar.holding.revolt.desc", "They hold the castle. Ride there and put them down, or give in. Beaten peasants yield and go home.",
                "Sie halten die Burg besetzt. Reite hin und schlag sie nieder, oder gib nach. Besiegte Bauern geben auf und gehen heim.");
        text.add("gui.kingdomsatwar.holding.betrayed", "Betrayed!", "Verraten!");
        text.add("gui.kingdomsatwar.holding.betrayed.desc", "Your steward wants the castle back and has opened the gate to old followers. The time for talking is over. Ride there and take it back!",
                "Dein Statthalter will die Burg zurück und hat alten Getreuen das Tor geöffnet. Zum Reden ist es zu spät. Reite hin und hol sie dir wieder!");
        text.add("gui.kingdomsatwar.holding.betrayed.fate", "Beat their leader in the castle and you decide again: mercy, dungeon or banishment.",
                "Besiegst du in der Burg den Anführer, entscheidest du noch einmal über sein Schicksal.");
        text.add("gui.kingdomsatwar.holding.led", "leads them in person.", "führt sie selbst an.");
        text.add("gui.kingdomsatwar.holding.rebels", "Rebels: %1$s of %2$s", "Aufständische: %1$s von %2$s");
        text.add("gui.kingdomsatwar.holding.left", "%s more minutes, then the castle is lost.", "Noch %s Minuten, dann ist die Burg verloren.");
        text.add("gui.kingdomsatwar.holding.demands", "What they want:", "Das verlangen sie:");
        text.add("gui.kingdomsatwar.holding.demand.tax", "· mild taxes and money for bread", "· milde Steuern und Geld für Brot");
        text.add("gui.kingdomsatwar.holding.demand.steward", "· the steward must go", "· der Statthalter muss gehen");
        text.add("gui.kingdomsatwar.holding.yield", "Give in", "Nachgeben");
        text.add("gui.kingdomsatwar.chart.govern", "Click: govern", "Klick: verwalten");

        // Meldungen
        text.add("holding.kingdomsatwar.vacant", "Your castle of %s has no steward. Without one the people grow restless.", "Deine Burg von %s hat keinen Statthalter. Ohne ihn werden die Leute unruhig.");
        text.add("holding.kingdomsatwar.vacant.hint", "Click your banner behind the throne, your castle on the war table's map, or type /kaw burg.",
                "Klick auf dein Banner hinter dem Thron, auf deine Burg auf der Karte am Feldherrentisch, oder gib /kaw burg ein.");
        text.add("holding.kingdomsatwar.appointed", "%1$s now governs the castle of %2$s for you.", "%1$s verwaltet jetzt für dich die Burg von %2$s.");
        text.add("holding.kingdomsatwar.dismissed", "%s packs and leaves.", "%s packt die Sachen und geht.");
        text.add("holding.kingdomsatwar.unpaid", "The coffers in %1$s are empty: %2$s guards have left.", "Die Burgkasse von %1$s ist leer: %2$s Burgmannen sind gegangen.");
        text.add("holding.kingdomsatwar.unrest", "Unrest in %s: the people whisper about an uprising.", "In %s gärt es: Die Leute reden von Aufstand.");
        text.add("holding.kingdomsatwar.whisper", "%1$s was seen at night with armed men near %2$s …", "%1$s wurde nachts mit Bewaffneten bei %2$s gesehen …");
        text.add("holding.kingdomsatwar.rose.title", "Uprising!", "Aufstand!");
        text.add("holding.kingdomsatwar.rose", "⚔ The people of %1$s have risen: %2$s of them hold your castle.", "⚔ Die Leute von %1$s haben sich erhoben: %2$s halten deine Burg besetzt.");
        text.add("holding.kingdomsatwar.rose.hint", "You have two days to ride there – or give in. Click here to see what they want.", "Du hast zwei Tage, um hinzureiten, oder du gibst nach. Klick hier, um zu sehen, was sie wollen.");
        text.add("holding.kingdomsatwar.rose.half", "The castle of %s will only hold for one more day!", "Die Burg von %s hält nur noch einen Tag!");
        text.add("holding.kingdomsatwar.betrayed.title", "Betrayal!", "Verrat!");
        text.add("holding.kingdomsatwar.betrayed", "⚔ %1$s has broken his oath and taken back the castle of %2$s!", "⚔ %1$s hat seinen Schwur gebrochen und sich die Burg von %2$s zurückgeholt!");
        text.add("holding.kingdomsatwar.betrayed.hint", "Win the castle back within two days, or it is lost. Click here for the castle window.", "Hol dir die Burg in zwei Tagen zurück, sonst ist sie verloren. Klick hier für das Burgfenster.");
        text.add("holding.kingdomsatwar.bar", "Uprising in %1$s: %2$s of %3$s", "Aufstand in %1$s: %2$s von %3$s");
        text.add("holding.kingdomsatwar.head_down", "Their leader has fallen! Many lay down their tools.", "Ihr Anführer ist besiegt! Viele werfen ihr Werkzeug weg.");
        text.add("holding.kingdomsatwar.quelled.title", "Uprising quelled", "Aufstand niedergeschlagen");
        text.add("holding.kingdomsatwar.quelled", "The castle of %s is yours again. The people go home.", "Die Burg von %s gehört wieder dir. Die Leute gehen heim.");
        text.add("holding.kingdomsatwar.yield.never", "%s will not talk.", "%s lässt nicht mit sich reden.");
        text.add("holding.kingdomsatwar.yielded", "You gave in: in %s the people cheer and go back to work.", "Du hast nachgegeben: In %s jubeln die Leute und gehen wieder an die Arbeit.");
        text.add("holding.kingdomsatwar.yielded.short", "They lay down their tools.", "Sie legen ihr Werkzeug nieder.");
        text.add("holding.kingdomsatwar.lost.title", "The castle is lost", "Die Burg ist verloren");
        text.add("holding.kingdomsatwar.lost", "The castle of %s has slipped from your hands. Its old house rules there again.", "Die Burg von %s ist dir entglitten. Dort herrscht wieder das alte Haus.");
        text.add("holding.kingdomsatwar.steward.stranger", "%s serves another lord.", "%s dient einem anderen Herrn.");
        text.add("holding.kingdomsatwar.none", "You do not own a castle.", "Du besitzt keine Burg.");
        text.add("holding.kingdomsatwar.list", "Your castles:", "Deine Burgen:");
        text.add("holding.kingdomsatwar.list.mood", "(mood %s)", "(Stimmung %s)");
        text.add("holding.kingdomsatwar.list.vacant", "(no steward)", "(kein Statthalter)");
        text.add("holding.kingdomsatwar.list.revolt", "(uprising!)", "(Aufstand!)");
        text.add("holding.kingdomsatwar.list.open", "Open the castle window", "Burgfenster öffnen");
        text.add("holding.kingdomsatwar.command.no_castle", "You are not standing in a castle.", "Du stehst in keiner Burg.");
        text.add("holding.kingdomsatwar.order.revolt", "During the uprising nobody listens to you.", "Im Aufstand hört niemand auf dich.");
        text.add("holding.kingdomsatwar.order.far", "You have to be in the castle for that.", "Dafür musst du in der Burg sein.");
        text.add("holding.kingdomsatwar.order.empty", "The coffers are empty.", "Die Burgkasse ist leer.");
        text.add("holding.kingdomsatwar.order.taken", "You take %s from the coffers.", "Du nimmst %s aus der Burgkasse.");
        text.add("holding.kingdomsatwar.order.nobody", "Without a steward nobody hires guards.", "Ohne Statthalter wirbt niemand Burgmannen an.");
        text.add("holding.kingdomsatwar.order.poor", "That costs %s. You do not have that much.", "Das kostet %s. So viel hast du nicht.");
        text.add("holding.kingdomsatwar.order.guards", "Guards: %s", "Burgmannen: %s");
        text.add("holding.kingdomsatwar.order.feast", "They feast until morning! Mood +%s", "Sie feiern bis zum Morgen! Stimmung +%s");
        text.add("holding.kingdomsatwar.order.bread", "They will not forget that. Mood +%s", "Das vergessen sie dir nicht. Stimmung +%s");
        text.add("holding.kingdomsatwar.order.bread.none", "You need %s loaves of bread for that.", "Dafür brauchst du %s Brote.");
        text.add("holding.kingdomsatwar.order.mend", "The masons repaired %s blocks.", "Die Maurer haben %s Blöcke ausgebessert.");

        // das Burgbuch
        text.add("holding.kingdomsatwar.note", "Day %1$s: %2$s", "Tag %1$s: %2$s");
        text.add("holding.kingdomsatwar.note.taken", "The castle is yours.", "Die Burg gehört dir.");
        text.add("holding.kingdomsatwar.note.appointed", "%1$s takes office.", "%1$s tritt den Dienst an.");
        text.add("holding.kingdomsatwar.note.dismissed", "%1$s has to go.", "%1$s muss gehen.");
        text.add("holding.kingdomsatwar.note.unpaid", "No pay: %2$s guards leave.", "Kein Sold: %2$s Burgmannen gehen.");
        text.add("holding.kingdomsatwar.note.mended", "%2$s blocks of wall repaired.", "%2$s Blöcke Mauer ausgebessert.");
        text.add("holding.kingdomsatwar.note.feast", "A feast for everyone.", "Ein Fest für alle.");
        text.add("holding.kingdomsatwar.note.bread", "Bread for the poor.", "Brot für die Armen.");
        text.add("holding.kingdomsatwar.note.fallen", "%1$s fell on watch.", "%1$s ist auf Wache gefallen.");
        text.add("holding.kingdomsatwar.note.rose", "Uprising! %2$s rebels.", "Aufstand! %2$s Leute.");
        text.add("holding.kingdomsatwar.note.betrayed", "%1$s has betrayed you.", "%1$s hat dich verraten.");
        text.add("holding.kingdomsatwar.note.quelled", "Uprising quelled.", "Aufstand niedergeschlagen.");
        text.add("holding.kingdomsatwar.note.yielded", "You gave in.", "Du hast nachgegeben.");
    }
}
