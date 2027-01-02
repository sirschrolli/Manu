package io.github.sirschrolli.kingdomsatwar.datagen;

/** Reiche zerfallen, neue entstehen (seit 2.0). */
final class FallLang {
    private FallLang() {}

    static void register(WarLang.Text text) {
        // ---- wie fest ein Reich steht (im Fenster des Gesandten)
        text.add("fall.kingdomsatwar.hold.restless", "unrest is growing", "es gärt");
        text.add("fall.kingdomsatwar.hold.brittle", "the realm is tottering", "das Reich wankt");
        text.add("fall.kingdomsatwar.hold.torn", "the throne is contested", "Streit um den Thron");
        // ---- woran es krankt
        text.add("fall.kingdomsatwar.cause.harvest", "The harvest has rotted, and the granaries are empty.", "Die Ernte ist verdorben, und die Speicher sind leer.");
        text.add("fall.kingdomsatwar.cause.taxes", "The taxes are so high that no one can pay them any more.", "Die Steuern sind so hoch, dass sie niemand mehr bezahlen kann.");
        text.add("fall.kingdomsatwar.cause.heirs", "The ruling family is at odds over the inheritance.", "Die Familie des Herrschers ist um das Erbe zerstritten.");
        text.add("fall.kingdomsatwar.cause.defeat", "One defeat after the other has cost the best men.", "Eine Niederlage nach der anderen hat die besten Männer gekostet.");
        text.add("fall.kingdomsatwar.cause.markets", "No one trades with them any more, and the markets are empty.", "Niemand handelt mehr mit ihnen, und die Märkte sind leer.");
        text.add("fall.kingdomsatwar.cause.ruler", "The old ruler is gone, and the heir is not obeyed by anyone.", "Der alte Herrscher ist fort, und auf den Erben hört niemand.");
        text.add("fall.kingdomsatwar.cause.rumours", "Evil rumours are going round, and no one trusts anyone any more.", "Böse Gerüchte gehen um, und keiner traut mehr dem anderen.");
        // ---- was die Boten sagen
        text.add("fall.kingdomsatwar.plea.rebel", "Things cannot go on like this in %1$s! %2$s My lord will claim the throne.", "So kann es in %1$s nicht weitergehen! %2$s Mein Herr will auf den Thron.");
        text.add("fall.kingdomsatwar.plea.ruler", "A traitor from %1$s wants the crown! %2$s But that gives him no right to it.", "Ein Verräter aus %1$s will die Krone! %2$s Aber das gibt ihm kein Recht dazu.");
        text.add("fall.kingdomsatwar.accept", "Half the pay now, the rest later – and a friend on the throne.", "Halber Lohn sofort, der Rest danach – und ein Freund auf dem Thron.");
        // ---- wie es ausging
        text.add("fall.kingdomsatwar.fallen", "%1$s is no more. %2$s has won the throne, and the land is now called %3$s.", "%1$s gibt es nicht mehr. %2$s hat den Thron gewonnen, und das Land heißt jetzt %3$s.");
        text.add("fall.kingdomsatwar.held", "%1$s has kept the throne. The rebels from %2$s are beaten, and %3$s breathes again.", "%1$s hat den Thron behalten. Die Aufständischen aus %2$s sind geschlagen, und %3$s atmet auf.");
        text.add("fall.kingdomsatwar.thanks", "In %s they will not forget what you have done. They owe you a favour.", "In %s vergisst man nicht, was du getan hast. Man schuldet dir einen Gefallen.");
        text.add("fall.kingdomsatwar.grudge", "You stood on the wrong side. In %s no one wants anything to do with you.", "Du standst auf der falschen Seite. In %s will niemand etwas mit dir zu tun haben.");
        text.add("fall.kingdomsatwar.speech", "%1$s: “%2$s”", "%1$s: „%2$s“");
        text.add("fall.kingdomsatwar.speech.1", "%1$s is history! From today a new banner flies here!", "%1$s ist Geschichte! Ab heute weht hier ein neues Banner!");
        text.add("fall.kingdomsatwar.speech.2", "Whoever served the old house and kneels now has nothing to fear from me.", "Wer dem alten Haus gedient hat und jetzt kniet, hat von mir nichts zu befürchten.");
        text.add("fall.kingdomsatwar.speech.3", "Rise! Long live %2$s!", "Erhebt euch! Es lebe %2$s!");
        text.add("embargo.kingdomsatwar.broken", "%s has broken apart. Your embargo is no longer needed.", "%s ist zerbrochen. Deine Handelssperre braucht es nicht mehr.");
        text.add("ward.kingdomsatwar.orphan", "%2$s is no more, and %1$s has no home to return to. From now on %1$s belongs to your settlement.",
                "%2$s gibt es nicht mehr, und %1$s kann nicht mehr nach Hause. Ab jetzt gehört %1$s zu deiner Siedlung.");
        // ---- was Reisende erzählen
        text.add("traveler.kingdomsatwar.news.merchant.restless", "I have just come from %1$s, %3$s blocks to the %2$s. You should see it. %4$s Mark my words: this will end badly.",
                "Ich komme gerade aus %1$s, %3$s Blöcke Richtung %2$s. Das solltest du sehen. %4$s Denk an meine Worte: Das nimmt kein gutes Ende.");
        text.add("traveler.kingdomsatwar.news.merchant.torn", "Stay away from %1$s, %3$s blocks to the %2$s! Two of them want the same throne there, and only one of them will get it.",
                "Halt dich fern von %1$s, %3$s Blöcke Richtung %2$s! Dort wollen zwei auf denselben Thron, und nur einer wird ihn bekommen.");
        text.add("traveler.kingdomsatwar.news.merchant.fallen", "Have you heard? %1$s is no more! %2$s now rules there, %5$s blocks to the %4$s, and it is called %3$s. I have to have all my papers written anew.",
                "Hast du schon gehört? %1$s gibt es nicht mehr! Dort herrscht jetzt %2$s, %5$s Blöcke Richtung %4$s, und es heißt %3$s. Alle meine Papiere muss ich neu schreiben lassen.");
        // ---- der Befehl
        text.add("fall.kingdomsatwar.command.none", "There is no lesser realm nearby whose castle someone has already seen", "Hier in der Gegend gibt es kein kleineres Reich, dessen Burg schon jemand gesehen hat");
        text.add("fall.kingdomsatwar.command.busy", "%s cannot break apart right now (it is at war, conquered or already torn)", "%s kann gerade nicht zerbrechen (es führt Krieg, ist erobert oder schon zerstritten)");
        text.add("fall.kingdomsatwar.command.begins", "%1$s is breaking apart: a claimant from %2$s is reaching for the throne. The battle: %3$s", "%1$s zerbricht: Ein Anwärter aus %2$s greift nach dem Thron. Die Schlacht: %3$s");
        text.add("fall.kingdomsatwar.command.fallen", "%1$s has fallen; %2$s now rules there", "%1$s ist untergegangen; dort herrscht jetzt %2$s");
        text.add("fall.kingdomsatwar.command.hold", "%1$s: hold %2$s of 100 (%3$s)", "%1$s: Halt %2$s von 100 (%3$s)");
        text.add("fall.kingdomsatwar.hold.firm", "stands firm", "steht fest");
    }
}
