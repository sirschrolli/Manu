package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der gesuchten Banditen (2.3.2): Steckbriefe, Tafel, Hauptleute, Kopfgeld. */
final class BountyLang {
    private BountyLang() {}

    private static final String[][] EPITHETS = {
            {"the Red", "der Rote"}, {"the Black", "der Schwarze"}, {"the Crooked", "der Krumme"}, {"the One-Eyed", "der Einäugige"},
            {"the Scarred", "der Narbige"}, {"the Lame", "der Hinkende"}, {"the Grey", "der Graue"}, {"the Toothless", "der Zahnlose"},
            {"the Bloody", "der Blutige"}, {"the Mute", "der Stumme"}, {"the Tall", "der Lange"}, {"the Fox", "der Fuchs"},
            {"the Wolf", "der Wolf"}, {"Ironfist", "Eisenfaust"}};
    private static final String[][] COMPASS = {
            {"to the north", "nördlich"}, {"to the north-east", "nordöstlich"}, {"to the east", "östlich"}, {"to the south-east", "südöstlich"},
            {"to the south", "südlich"}, {"to the south-west", "südwestlich"}, {"to the west", "westlich"}, {"to the north-west", "nordwestlich"}};

    static void register(HeroLang.Text text) {
        text.add("bounty.kingdomsatwar.name", "%s %s", "%s %s");
        for (int i = 0; i < EPITHETS.length; i++) {
            text.add("bounty.kingdomsatwar.epithet." + i, EPITHETS[i][0], EPITHETS[i][1]);
        }
        for (int i = 0; i < COMPASS.length; i++) {
            text.add("bounty.kingdomsatwar.compass." + i, COMPASS[i][0], COMPASS[i][1]);
        }
        text.add("bounty.kingdomsatwar.direction", "about %s blocks %s", "etwa %s Blöcke %s");
        // die Rufe des Hauptmanns
        text.add("bounty.kingdomsatwar.shout", "<%s> %s", "<%s> %s");
        text.add("bounty.kingdomsatwar.shout.spotted.0", "A bounty hunter! Get him!", "Ein Kopfgeldjäger! Packt ihn!");
        text.add("bounty.kingdomsatwar.shout.spotted.1", "Someone's after the bounty – not with us!", "Da will sich einer das Kopfgeld holen – nicht mit uns!");
        text.add("bounty.kingdomsatwar.shout.spotted.2", "To arms, lads!", "Zu den Waffen, Männer!");
        text.add("bounty.kingdomsatwar.shout.death.0", "Curse you … may you choke on that gold …", "Verflucht … sollst du an dem Gold ersticken …");
        text.add("bounty.kingdomsatwar.shout.death.1", "That … was … my camp …", "Das … war … mein Lager …");
        text.add("bounty.kingdomsatwar.shout.death.2", "Take the ring … it'll bring you … no luck …", "Nimm den Ring … er bringt dir … kein Glück …");
        // Meldungen
        text.add("message.kingdomsatwar.bounty.taken", "This wanted poster has already been taken.", "Dieser Steckbrief ist schon vergeben.");
        text.add("message.kingdomsatwar.bounty.took", "Wanted poster taken – %s. Bounty: %s. The camp lies %s.",
                "Steckbrief genommen – %s. Kopfgeld: %s. Das Lager liegt %s.");
        text.add("message.kingdomsatwar.bounty.unknown", "Nobody here knows of this gang.", "Von dieser Bande weiß hier niemand.");
        text.add("message.kingdomsatwar.bounty.paid", "The bounty has already been paid (%s).", "Das Kopfgeld ist schon ausgezahlt (%s).");
        text.add("message.kingdomsatwar.bounty.reward", "Bounty paid – %s: %s.", "Kopfgeld ausgezahlt – %s: %s.");
        text.add("message.kingdomsatwar.bounty.reward_loot", "Bounty paid – %s: %s, and the caravan's loot back: %s.",
                "Kopfgeld ausgezahlt – %s: %s, dazu die Beute der Karawane zurück: %s.");
        text.add("message.kingdomsatwar.map_table.wanted", "A wanted poster lies on the map table – %s. The camp lies %s.",
                "Ein Steckbrief liegt am Kartentisch – %s. Das Lager liegt %s.");
        // Gegenstände, Block, Wesen
        text.add("item.kingdomsatwar.wanted_poster", "Wanted Poster", "Steckbrief");
        text.add("item.kingdomsatwar.wanted_poster.blank", "An empty wanted poster", "Ein leerer Steckbrief");
        text.add("item.kingdomsatwar.wanted_poster.name", "Wanted: %s", "Gesucht: %s");
        text.add("item.kingdomsatwar.wanted_poster.camp", "Camp near %s / %s", "Lager bei %s / %s");
        text.add("item.kingdomsatwar.wanted_poster.reward", "Bounty:", "Kopfgeld:");
        text.add("item.kingdomsatwar.wanted_poster.loot", "Caravan loot:", "Beute der Karawane:");
        text.add("item.kingdomsatwar.wanted_poster.done", "Bounty paid", "Kopfgeld ausgezahlt");
        text.add("item.kingdomsatwar.wanted_poster.hint", "Right-click to read it", "Rechtsklick: genau ansehen");
        text.add("item.kingdomsatwar.captain_ring", "Captain's Signet Ring", "Siegelring des Hauptmanns");
        text.add("item.kingdomsatwar.captain_ring.of", "Taken from: %s", "Abgenommen: %s");
        text.add("item.kingdomsatwar.captain_ring.hint", "Bring it to a wanted board for the bounty", "Bring ihn zu einer Steckbrieftafel – dort gibt es das Kopfgeld");
        text.add("block.kingdomsatwar.wanted_board", "Wanted Board", "Steckbrieftafel");
        text.add("lore.kingdomsatwar.wanted_board.1", "Three wanted bandit captains – new ones every week", "Drei gesuchte Bandenhauptleute – jede Woche neue");
        text.add("lore.kingdomsatwar.wanted_board.2", "A captain's ring pays the bounty here", "Hier bringt der Ring eines Hauptmanns das Kopfgeld");
        text.add("entity.kingdomsatwar.bandit_captain", "Bandit Captain", "Bandenhauptmann");
        // die Fenster
        text.add("gui.kingdomsatwar.wanted_board.title", "Wanted", "Steckbriefe");
        text.add("gui.kingdomsatwar.wanted_board.take", "Take", "Nehmen");
        text.add("gui.kingdomsatwar.wanted_board.none", "Nobody is wanted in this area right now.", "In dieser Gegend wird gerade niemand gesucht.");
        text.add("gui.kingdomsatwar.wanted.title", "WANTED", "GESUCHT");
        text.add("gui.kingdomsatwar.wanted.reward", "Bounty", "Kopfgeld");
        text.add("gui.kingdomsatwar.wanted.alive", "Dead or alive", "Tot oder lebendig");
        text.add("gui.kingdomsatwar.wanted.loot", "plus the caravan's loot", "dazu die Beute der Karawane");
        text.add("gui.kingdomsatwar.wanted.camp", "Camp: %s", "Lager: %s");
        text.add("gui.kingdomsatwar.wanted.coords", "(X %s, Z %s)", "(X %s, Z %s)");
        text.add("gui.kingdomsatwar.wanted.state.waiting", "Nobody has seen the camp yet", "Noch hat niemand das Lager gesehen");
        text.add("gui.kingdomsatwar.wanted.state.camped", "The gang is camping there", "Die Bande lagert dort");
        text.add("gui.kingdomsatwar.wanted.state.broken", "The captain is dead – take his ring to a wanted board", "Der Hauptmann ist tot – sein Ring zur Tafel");
        text.add("gui.kingdomsatwar.wanted.state.closed", "The bounty has been paid", "Das Kopfgeld ist ausgezahlt");
        text.add("gui.kingdomsatwar.wanted.state.unknown", "Nobody knows of this gang", "Von dieser Bande weiß niemand");
        text.add("gui.kingdomsatwar.wanted.stamp.taken", "TAKEN", "VERGEBEN");
        text.add("gui.kingdomsatwar.wanted.stamp.taken.hint", "Someone is hunting him", "Jemand jagt ihn schon");
        text.add("gui.kingdomsatwar.wanted.stamp.broken", "DEFEATED", "BESIEGT");
        text.add("gui.kingdomsatwar.wanted.stamp.broken.hint", "The ring has not been handed in", "Der Ring fehlt noch");
        text.add("gui.kingdomsatwar.wanted.stamp.closed", "SETTLED", "ERLEDIGT");
        text.add("gui.kingdomsatwar.wanted.stamp.closed.hint", "The bounty has been paid", "Kopfgeld ausgezahlt");
        text.add("gui.kingdomsatwar.map_table.camp", "Bandit camp: %s", "Bandenlager: %s");
        text.add("gui.kingdomsatwar.map_table.camp.waiting", "Nobody has seen it yet", "Noch nicht gesehen");
        text.add("gui.kingdomsatwar.map_table.camp.camped", "The gang is camping there", "Die Bande lagert dort");
        text.add("gui.kingdomsatwar.map_table.camp.broken", "Captain defeated – his ring brings the bounty", "Hauptmann besiegt – sein Ring bringt das Kopfgeld");
    }
}
