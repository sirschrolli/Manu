package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu den Reichen der Spieler (3.0.3): Bündnis, Fehde, Frieden, Lehnseid, Tribut, Herold, Grenze und der Reiter „Reiche“. */
final class LordLang {
    private LordLang() {}

    static void register(HeroLang.Text text) {
        text.add("lords.kingdomsatwar.lord_of", "Lord: %s", "Herr: %s");

        // wie ein Reich zum eigenen steht
        text.add("lords.kingdomsatwar.standing.peace", "Peace", "Frieden");
        text.add("lords.kingdomsatwar.standing.truce", "Truce", "Waffenruhe");
        text.add("lords.kingdomsatwar.standing.alliance", "Alliance", "Bündnis");
        text.add("lords.kingdomsatwar.standing.war", "Feud", "Fehde");
        text.add("lords.kingdomsatwar.standing.vassal", "Your vassal", "Dein Vasall");
        text.add("lords.kingdomsatwar.standing.liege", "Your liege", "Dein Lehnsherr");
        text.add("lords.kingdomsatwar.standing.fellow", "Under the same liege", "Unter demselben Lehnsherrn");

        // der Herold (an alle)
        text.add("lords.kingdomsatwar.herald.feud", "⚔ A herald proclaims: %s declares a feud on %s!",
                "⚔ Ein Herold ruft aus: %s sagt %s die Fehde an!");
        text.add("lords.kingdomsatwar.herald.alliance", "A herald proclaims: %s and %s have sworn an alliance.",
                "Ein Herold ruft aus: %s und %s haben ein Bündnis geschlossen.");
        text.add("lords.kingdomsatwar.herald.peace", "A herald proclaims: %s and %s have made peace.",
                "Ein Herold ruft aus: %s und %s haben Frieden geschlossen.");
        text.add("lords.kingdomsatwar.herald.fealty", "A herald proclaims: %s swears fealty to %s.",
                "Ein Herold ruft aus: %s leistet %s den Lehnseid.");
        text.add("lords.kingdomsatwar.herald.released", "A herald proclaims: %s releases %s from fealty.",
                "Ein Herold ruft aus: %s entlässt %s aus dem Lehnseid.");
        text.add("lords.kingdomsatwar.herald.renounced", "⚔ A herald proclaims: %s renounces %s – broken fealty means feud!",
                "⚔ Ein Herold ruft aus: %s sagt sich von %s los – Lehnsbruch heißt Fehde!");
        text.add("lords.kingdomsatwar.herald.dissolved", "A herald proclaims: %s ends the alliance with %s.",
                "Ein Herold ruft aus: %s löst das Bündnis mit %s.");

        // Angebote im Chat
        text.add("lords.kingdomsatwar.offer.alliance", "%s (lord %s) offers you an alliance.", "%s (Herr %s) bietet dir ein Bündnis an.");
        text.add("lords.kingdomsatwar.offer.peace", "%s (lord %s) asks you for peace.", "%s (Herr %s) bittet dich um Frieden.");
        text.add("lords.kingdomsatwar.offer.fealty", "%s (lord %s) wants to swear fealty to you – as your vassal.",
                "%s (Herr %s) will dir den Lehnseid leisten – als dein Vasall.");
        text.add("lords.kingdomsatwar.accept", "[Accept]", "[Annehmen]");
        text.add("lords.kingdomsatwar.decline", "[Decline]", "[Ablehnen]");
        text.add("lords.kingdomsatwar.accept_hint.alliance", "Your armies will fight side by side", "Eure Heere kämpfen dann Seite an Seite");
        text.add("lords.kingdomsatwar.accept_hint.peace", "The feud ends; three days of truce follow", "Die Fehde endet; drei Tage Waffenruhe folgen");
        text.add("lords.kingdomsatwar.accept_hint.fealty", "He pays you tribute every day and follows you into every feud",
                "Er zahlt dir jeden Tag Tribut und folgt dir in jede Fehde");
        text.add("lords.kingdomsatwar.declined.alliance", "%s declines your alliance.", "%s lehnt dein Bündnis ab.");
        text.add("lords.kingdomsatwar.declined.peace", "%s refuses peace.", "%s lehnt den Frieden ab.");
        text.add("lords.kingdomsatwar.declined.fealty", "%s does not accept your oath of fealty.", "%s nimmt deinen Lehnseid nicht an.");
        text.add("lords.kingdomsatwar.accepted.alliance", "%s accepts your alliance!", "%s nimmt dein Bündnis an!");
        text.add("lords.kingdomsatwar.accepted.peace", "%s accepts peace – three days of truce.", "%s nimmt den Frieden an – drei Tage Waffenruhe.");
        text.add("lords.kingdomsatwar.accepted.fealty", "%s accepts your oath – you are now their vassal.",
                "%s nimmt deinen Lehnseid an – du bist nun Vasall.");

        // was daraus wurde (Hinweis im Fenster)
        text.add("lords.kingdomsatwar.done.declined", "You declined the offer of %s.", "Du hast das Angebot von %s abgelehnt.");
        text.add("lords.kingdomsatwar.done.war", "You declared a feud on %s.", "Du hast %s die Fehde angesagt.");
        text.add("lords.kingdomsatwar.done.dissolved", "The alliance with %s is over.", "Das Bündnis mit %s ist gelöst.");
        text.add("lords.kingdomsatwar.done.released", "%s is no longer your vassal.", "%s ist nicht mehr dein Vasall.");
        text.add("lords.kingdomsatwar.done.renounced", "You renounced %s – now there is feud.", "Du hast dich von %s losgesagt – nun herrscht Fehde.");
        text.add("lords.kingdomsatwar.done.offered.alliance", "Alliance offered to %s – waiting for an answer.",
                "Bündnis an %s angeboten – warte auf Antwort.");
        text.add("lords.kingdomsatwar.done.offered.peace", "Peace offered to %s – waiting for an answer.",
                "%s um Frieden gebeten – warte auf Antwort.");
        text.add("lords.kingdomsatwar.done.offered.fealty", "Oath of fealty offered to %s – waiting for an answer.",
                "%s den Lehnseid angeboten – warte auf Antwort.");
        text.add("lords.kingdomsatwar.done.concluded.alliance", "Alliance with %s!", "Bündnis mit %s!");
        text.add("lords.kingdomsatwar.done.concluded.peace", "Peace with %s – three days of truce.", "Frieden mit %s – drei Tage Waffenruhe.");
        text.add("lords.kingdomsatwar.done.concluded.fealty", "%s is now your vassal.", "%s ist jetzt dein Vasall.");

        // warum nicht
        text.add("lords.kingdomsatwar.refused.not_lord", "Only the lord of the settlement negotiates for it.",
                "Nur der Herr der Siedlung verhandelt für sie.");
        text.add("lords.kingdomsatwar.refused.gone", "That realm no longer exists.", "Dieses Reich gibt es nicht mehr.");
        text.add("lords.kingdomsatwar.refused.no_offer", "There is no offer (any more).", "Da liegt kein Angebot (mehr) vor.");
        text.add("lords.kingdomsatwar.refused.vassal", "As a vassal you do not negotiate yourself – your liege does.",
                "Als Vasall verhandelst du nicht selbst – das tut dein Lehnsherr.");
        text.add("lords.kingdomsatwar.refused.their_liege", "That realm is a fief – negotiate with its liege.",
                "Dieses Reich ist ein Lehen – verhandle mit seinem Lehnsherrn.");
        text.add("lords.kingdomsatwar.refused.truce", "There is a truce – no feud yet.", "Es herrscht Waffenruhe – noch keine Fehde.");
        text.add("lords.kingdomsatwar.refused.standing", "That is not possible right now.", "Das geht gerade nicht.");
        text.add("lords.kingdomsatwar.refused.has_vassals", "Whoever has vassals does not become one.", "Wer selbst Vasallen hat, wird nicht Vasall.");
        text.add("lords.kingdomsatwar.refused.no_realm", "You do not rule a settlement with a town banner.",
                "Du regierst keine Siedlung mit Stadtbanner.");

        // Tribut
        text.add("lords.kingdomsatwar.tribute.paid", "You pay %s tribute to %s.", "Du zahlst %s Tribut an %s.");
        text.add("lords.kingdomsatwar.tribute.received", "Tribute of %s from your vassal %s.", "Tribut von %s – von deinem Vasallen %s.");

        // /kaw reich
        text.add("lords.kingdomsatwar.list.title", "The realms and %s:", "Die Reiche und %s:");
        text.add("lords.kingdomsatwar.list.none", "No other player rules a settlement with a town banner yet.",
                "Noch regiert kein anderer Spieler eine Siedlung mit Stadtbanner.");

        // an der Grenze und bei der Wache
        text.add("border.kingdomsatwar.enter_town_allied", "Land of %s (%s) – allied", "Land von %s (%s) – verbündet");
        text.add("border.kingdomsatwar.enter_town_enemy", "Enemy land: %s (%s)!", "Feindesland: %s (%s)!");
        text.add("border.kingdomsatwar.enter_town_vassal", "Land of %s (%s) – your fief", "Land von %s (%s) – dein Lehen");
        text.add("border.kingdomsatwar.enter_town_liege", "Land of %s (%s) – your liege", "Land von %s (%s) – dein Lehnsherr");
        text.add("border.kingdomsatwar.watch.lord", "%s of %s", "%s aus %s");
        text.add("border.kingdomsatwar.watch.lord_men", "%s men of %s", "%s Leute aus %s");

        // der Reiter „Reiche“ im Stadtfenster
        text.add("gui.kingdomsatwar.town.tab.realms", "Realms", "Reiche");
        text.add("gui.kingdomsatwar.town.realms.title", "Realms of the other players", "Reiche der anderen Spieler");
        text.add("gui.kingdomsatwar.town.realms.free", "Your realm is free", "Dein Reich ist frei");
        text.add("gui.kingdomsatwar.town.realms.vassal_of", "Vassal of %s", "Vasall von %s");
        text.add("gui.kingdomsatwar.town.realms.liege_of", "Liege of %s", "Lehnsherr über %s");
        text.add("gui.kingdomsatwar.town.realms.none",
                "No other player rules a settlement with a town banner yet. When others found one, you forge alliances here, declare "
                        + "feuds and swear or take oaths of fealty.",
                "Noch regiert kein anderer Spieler eine Siedlung mit Stadtbanner. Gründen andere eine, schließt du hier Bündnisse, sagst "
                        + "Fehden an und leistest oder nimmst den Lehnseid.");
        text.add("gui.kingdomsatwar.town.realms.rules",
                "Alliance: the armies fight side by side · Feud: they fight each other, the guards report the enemy · Fealty: the vassal "
                        + "pays daily tribute and follows his liege",
                "Bündnis: die Heere kämpfen Seite an Seite · Fehde: sie bekämpfen einander, die Wachen melden den Feind · Lehnseid: der "
                        + "Vasall zahlt täglich Tribut und folgt seinem Herrn");
        text.add("gui.kingdomsatwar.town.realms.co_ruler", "%s negotiates for the settlement.", "Für die Siedlung verhandelt %s.");
        text.add("gui.kingdomsatwar.town.realms.status.truce", "Truce (%s more days)", "Waffenruhe (noch %s T.)");
        text.add("gui.kingdomsatwar.town.realms.status.war", "Feud!", "Fehde!");
        text.add("gui.kingdomsatwar.town.realms.status.vassal", "Your vassal · %s a day", "Dein Vasall · %s am Tag");
        text.add("gui.kingdomsatwar.town.realms.status.liege", "Your liege · %s a day", "Dein Lehnsherr · %s am Tag");
        text.add("gui.kingdomsatwar.town.realms.derived", "(through the liege)", "(über den Lehnsherrn)");
        text.add("gui.kingdomsatwar.town.realms.owed", "owes %s", "schuldet %s");
        text.add("gui.kingdomsatwar.town.realms.incoming.alliance", "offers an alliance", "bietet ein Bündnis an");
        text.add("gui.kingdomsatwar.town.realms.incoming.peace", "asks for peace", "bittet um Frieden");
        text.add("gui.kingdomsatwar.town.realms.incoming.fealty", "wants to be your vassal", "will dein Vasall werden");
        text.add("gui.kingdomsatwar.town.realms.outgoing", "waiting for an answer …", "wartet auf Antwort …");
        text.add("gui.kingdomsatwar.town.realms.confirm", "Sure?", "Sicher?");
        for (String[] action : new String[][] {{"alliance", "Alliance", "Bündnis"}, {"war", "Feud", "Fehde"}, {"peace", "Peace", "Frieden"},
                {"fealty", "Fealty", "Lehnseid"}, {"surrender", "Yield", "Ergeben"}, {"accept", "Accept", "Annehmen"},
                {"decline", "Decline", "Ablehnen"}, {"dissolve", "Dissolve", "Lösen"}, {"release", "Release", "Freilassen"},
                {"renounce", "Renounce", "Lossagen"}}) {
            text.add("gui.kingdomsatwar.town.realms.do." + action[0], action[1], action[2]);
        }
        text.add("gui.kingdomsatwar.town.realms.hint.alliance", "Offer %s an alliance: your armies will fight side by side.",
                "Biete %s ein Bündnis an: Eure Heere kämpfen dann Seite an Seite.");
        text.add("gui.kingdomsatwar.town.realms.hint.war",
                "Declare a feud on %s: your soldiers attack each other, the guards report the enemy. A herald proclaims it.",
                "Sage %s die Fehde an: Eure Soldaten greifen einander an, die Wachen melden den Feind. Ein Herold ruft es aus.");
        text.add("gui.kingdomsatwar.town.realms.hint.peace", "Ask %s for peace: three days of truce follow.",
                "Bitte %s um Frieden: Danach herrschen drei Tage Waffenruhe.");
        text.add("gui.kingdomsatwar.town.realms.hint.fealty",
                "Swear fealty to %s: you pay %s a day and follow your liege – his allies and enemies become yours.",
                "Leiste %s den Lehnseid: Du zahlst %s am Tag und folgst deinem Lehnsherrn – seine Verbündeten und Feinde werden deine.");
        text.add("gui.kingdomsatwar.town.realms.hint.surrender", "Yield to %s: the feud ends and you become their vassal (%s a day).",
                "Ergib dich %s: Die Fehde endet, und du wirst sein Vasall (%s am Tag).");
        text.add("gui.kingdomsatwar.town.realms.hint.accept", "Accept the offer of %s.", "Nimm das Angebot von %s an.");
        text.add("gui.kingdomsatwar.town.realms.hint.decline", "Decline the offer of %s.", "Lehne das Angebot von %s ab.");
        text.add("gui.kingdomsatwar.town.realms.hint.dissolve", "End the alliance with %s.", "Löse das Bündnis mit %s.");
        text.add("gui.kingdomsatwar.town.realms.hint.release", "Release %s from fealty: no more tribute.",
                "Entlasse %s aus dem Lehnseid: kein Tribut mehr.");
        text.add("gui.kingdomsatwar.town.realms.hint.renounce", "Renounce %s: broken fealty means feud!",
                "Sag dich von %s los: Lehnsbruch heißt Fehde!");
    }
}
