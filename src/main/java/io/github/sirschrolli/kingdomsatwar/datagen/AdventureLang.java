package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte zu den Abenteuern (3.1): die Questreihen (Geschichten in Kapiteln, das Fenster des Gildenherolds, Meldungen im Chat), die
 * Schatulle der Karawane und das Wagenrad; seit 3.1.1 das Labyrinth, der Minotaurus und seine Labrys; seit 3.1.2 die Ebenen des
 * Tiefen Kerkers; seit 3.1.3 die Piraten.
 */
final class AdventureLang {
    private AdventureLang() {}

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.caravan_casket", "Caravan Casket", "Schatulle der Karawane");
        text.add("lore.kingdomsatwar.caravan_casket.1", "Heavy with silver and seals", "Schwer von Silber und Siegeln");
        text.add("lore.kingdomsatwar.caravan_casket.2", "Bring it back to a guild herald", "Bring sie einem Gildenherold zurück");
        text.add("block.kingdomsatwar.wagon_wheel", "Wagon Wheel", "Wagenrad");
        text.add("lore.kingdomsatwar.wagon_wheel.1", "Lies on the ground, leans on a wall or hangs from the ceiling",
                "Liegt am Boden, lehnt an der Wand oder hängt unter der Decke");

        gui(text);
        chat(text);
        caravan(text);
        crypt(text);
        masters(text);
        labyrinth(text);
        deepDungeon(text);
        pirates(text);
    }

    /** Die Piraten (3.1.3): die Wesen, das Entermesser, die Schatzkarte, die Namen und Rufe der Kapitäne. */
    private static void pirates(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.pirate", "Pirate", "Pirat");
        text.add("entity.kingdomsatwar.pirate_captain", "Pirate Captain", "Piratenkapitän");
        text.add("item.kingdomsatwar.pirate_spawn_egg", "Pirate Spawn Egg", "Piraten-Spawn-Ei");
        text.add("item.kingdomsatwar.pirate_captain_spawn_egg", "Pirate Captain Spawn Egg", "Piratenkapitän-Spawn-Ei");
        text.add("item.kingdomsatwar.cutlass", "Cutlass", "Entermesser");
        text.add("lore.kingdomsatwar.cutlass.1", "Short, broad and quick – the saber of pirates", "Kurz, breit und schnell – der Säbel der Piraten");
        text.add("item.kingdomsatwar.pirate_treasure_map", "Pirate Treasure Map", "Schatzkarte der Piraten");
        text.add("item.kingdomsatwar.tide_chart", "Sea Chart to the Tide Shrine", "Seekarte zum Gezeitenschrein");
        String[][] names = {{"Captain Redbeard", "Kapitän Rotbart"}, {"Captain One-Eye", "Kapitän Einauge"},
                {"Captain Sharktooth", "Kapitän Haifischzahn"}, {"Captain Powderkeg", "Kapitän Pulverfass"},
                {"Captain Saltbeard", "Kapitän Salzbart"}, {"Captain Keelhauler", "Kapitän Kielholer"},
                {"Captain Crookblade", "Kapitän Krummsäbel"}, {"Captain Gallowsrope", "Kapitän Galgenstrick"}};
        for (int i = 0; i < names.length; i++) {
            text.add("entity.kingdomsatwar.pirate_captain.name." + i, names[i][0], names[i][1]);
        }
        text.add("pirate.kingdomsatwar.shout", "%s: “%s”", "%s: „%s“");
        String[][] spotted = {{"All hands on deck!", "Alle Mann an Deck!"}, {"Board 'em, lads!", "Entert sie, Jungs!"},
                {"You'll be keelhauled for this!", "Dafür wirst du kielgeholt!"}};
        String[][] death = {{"My treasure… you'll never find it…", "Mein Schatz … den findet ihr nie …"}, {"A curse upon ye!", "Fluch über euch!"},
                {"Tell the crew… the map…", "Sagt der Mannschaft … die Karte …"}};
        for (int i = 0; i < 3; i++) {
            text.add("pirate.kingdomsatwar.shout.spotted." + i, spotted[i][0], spotted[i][1]);
            text.add("pirate.kingdomsatwar.shout.death." + i, death[i][0], death[i][1]);
        }
    }

    /** Die Ebenen des Tiefen Kerkers (3.1.2): ihr Name groß im Bild, darunter wie tief. */
    private static void deepDungeon(HeroLang.Text text) {
        String[][] levels = {{"The Guardroom", "Die Wachstube", "First level of the Deep Dungeon", "Erste Ebene des Tiefen Kerkers"},
                {"The Oubliette", "Das Verlies", "Second level of the Deep Dungeon", "Zweite Ebene des Tiefen Kerkers"},
                {"The Torture Chamber", "Die Folterkammer", "Third level of the Deep Dungeon", "Dritte Ebene des Tiefen Kerkers"},
                {"The Deepest Dungeon", "Das tiefste Verlies", "The bottom of the Deep Dungeon", "Der Grund des Tiefen Kerkers"}};
        for (int n = 0; n < levels.length; n++) {
            text.add("dungeon.kingdomsatwar.deep_dungeon.level." + n, levels[n][0], levels[n][1]);
            text.add("dungeon.kingdomsatwar.deep_dungeon.depth." + n, levels[n][2], levels[n][3]);
        }
    }

    /** Labyrinth und Minotaurus (3.1.1). */
    private static void labyrinth(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.minotaur", "Asterion, the Minotaur", "Asterion, der Minotaurus");
        text.add("item.kingdomsatwar.minotaur_spawn_egg", "Minotaur Spawn Egg", "Minotaurus-Spawn-Ei");
        text.add("boss.kingdomsatwar.minotaur.named", "%s", "%s");
        text.add("item.kingdomsatwar.labrys", "Labrys", "Labrys");
        text.add("lore.kingdomsatwar.labrys.1", "The double axe of the Minotaur", "Die Doppelaxt des Minotaurus");
        text.add("lore.kingdomsatwar.labrys.2", "Heavy and slow – it splits shields", "Schwer und langsam – sie spaltet Schilde");
        // der Bann des Labyrinths (3.2.1)
        String m = "message.kingdomsatwar.labyrinth.";
        text.add(m + "no_break", "An old ward lies on the labyrinth – its walls yield to no pick.",
                "Ein alter Bann liegt auf dem Labyrinth – seine Mauern weichen keiner Hacke.");
        text.add(m + "no_place", "Nothing you build holds in the labyrinth – only torches to mark your way.",
                "Im Labyrinth hält nichts, was du baust – nur Fackeln, um den Weg zu zeichnen.");
        text.add(m + "no_wings", "No wings carry you above the labyrinth.", "Über dem Labyrinth tragen keine Schwingen.");
        text.add(m + "no_walls", "The hedge suffers no one on its walls.", "Die Hecke duldet niemanden auf ihren Mauern.");
        text.add(m + "no_leap", "The ward of the labyrinth swallows your leap.", "Der Bann des Labyrinths verschluckt deinen Sprung.");
    }

    private static void gui(HeroLang.Text text) {
        text.add("gui.kingdomsatwar.quests.tab.quests", "Quests", "Aufträge");
        text.add("gui.kingdomsatwar.quests.tab.chains", "Quest Chains", "Questreihen");
        String p = "gui.kingdomsatwar.chains.";
        text.add(p + "title", "Quest Chains", "Questreihen");
        text.add(p + "finished", "Chains: %s/%s", "Reihen: %s/%s");
        text.add(p + "chapters", "%s chapters", "%s Kapitel");
        text.add(p + "chapter_of", "Chapter %s of %s", "Kapitel %s von %s");
        text.add(p + "locked", "From hero level %s", "Ab Heldenstufe %s");
        text.add(p + "done", "Completed", "Abgeschlossen");
        text.add(p + "future", "…", "…");
        text.add(p + "chapter_line", "%s. %s", "%s. %s");
        text.add(p + "where", "Destination: %s", "Ziel: %s");
        text.add(p + "where_unknown", "The herald does not know where exactly", "Wo genau, weiß der Herold nicht");
        text.add(p + "report_here", "Report to the herald – turn in here", "Berichte dem Herold – hier abgeben");
        text.add(p + "start", "Begin", "Beginnen");
        text.add(p + "busy", "You are already following another chain", "Du verfolgst schon eine andere Reihe");
        text.add(p + "turn_in", "Turn in", "Abgeben");
        text.add(p + "missing", "You are still missing something", "Dir fehlt noch etwas");
        text.add(p + "outside", "This chapter is fulfilled out there", "Dieses Kapitel erfüllt sich draußen");
        text.add(p + "abandon", "Give up the chain", "Die Reihe aufgeben");
        text.add(p + "abandon_confirm", "Click again to give up", "Zum Aufgeben noch einmal klicken");
        text.add(p + "reward", "Reward at the end", "Lohn am Ende");
        text.add(p + "reward_bonus", "and a gift from the guild (a trinket)", "dazu ein Geschenk der Gilde (ein Schmuckstück)");
        text.add(p + "reward_chapters", "Each chapter pays a little on its own", "Jedes Kapitel bringt für sich ein wenig");
    }

    private static void chat(HeroLang.Text text) {
        String p = "quest.kingdomsatwar.chain.";
        text.add(p + "chapter_header", "“%s” – Chapter %s: %s", "„%s“ – Kapitel %s: %s");
        text.add(p + "goal_line", "Goal: %s", "Ziel: %s");
        text.add(p + "where", "(%s)", "(%s)");
        text.add(p + "goal.gang", "Defeat the gang's captain (%s)", "Besiege den Hauptmann der Bande (%s)");
        text.add(p + "goal.bring", "Bring %s × %s to a guild herald", "Bringe %s × %s zu einem Gildenherold");
        text.add(p + "goal.hunt", "Slay %s %s", "Erlege %s %s");
        text.add(p + "goal.report", "Return to a guild herald", "Kehre zu einem Gildenherold zurück");
        text.add(p + "chapter_done", "Chapter done: %s", "Kapitel geschafft: %s");
        text.add(p + "finished", "Quest chain “%s” completed! Reward: %s, %s hero experience, +%s fame",
                "Questreihe „%s“ abgeschlossen! Lohn: %s, %s Heldenerfahrung, +%s Ansehen");
        text.add(p + "bonus", "And a gift from the guild: %s", "Dazu ein Geschenk der Gilde: %s");
    }

    private static void caravan(HeroLang.Text text) {
        String p = "quest.kingdomsatwar.chain.caravan";
        text.add(p + ".title", "The Lost Caravan", "Die verschwundene Karawane");
        text.add(p + ".intro", "A caravan with cloth and spices never arrived. The guild fears the worst – and seeks someone to follow its trail.",
                "Eine Karawane mit Tuch und Gewürzen ist nie angekommen. Die Gilde fürchtet das Schlimmste – und sucht jemanden, der ihrer Spur folgt.");
        chapter(text, p + ".trail", "The Trail", "Spurensuche",
                "The caravan set out days ago. Follow its trail and find out what happened to it.",
                "Die Karawane brach vor Tagen auf. Folge ihrer Spur und finde heraus, was ihr zugestoßen ist.",
                "The wagon lies overturned by the road, the crates broken open. Among the wreckage you find the sign of a gang.",
                "Der Wagen liegt umgestürzt am Weg, die Kisten sind aufgebrochen. Zwischen den Trümmern findest du das Zeichen einer Bande.");
        text.add(p + ".trail.goal", "Find the caravan", "Finde die Karawane");
        chapter(text, p + ".gang", "The Gang's Camp", "Das Lager der Bande",
                "The sign belongs to a gang – their captain is called %s. Their camp is not far. Confront him: he carries the stolen goods.",
                "Das Zeichen gehört einer Bande – ihr Hauptmann heißt %s. Ihr Lager ist nicht weit. Stell ihn: Er trägt das Diebesgut bei sich.",
                "The captain has fallen. With him lies the caravan's casket.",
                "Der Hauptmann ist gefallen. Bei ihm liegt die Schatulle der Karawane.");
        chapter(text, p + ".casket", "Homecoming", "Heimkehr",
                "The caravan's casket is heavy with silver and seals. Bring it back to a guild herald.",
                "Die Schatulle der Karawane ist schwer von Silber und Siegeln. Bring sie einem Gildenherold zurück.",
                "The guild sends word to the caravan's merchants. The roads are a little safer now.",
                "Die Gilde schickt Nachricht an die Händler der Karawane. Die Wege sind ein wenig sicherer geworden.");
    }

    private static void crypt(HeroLang.Text text) {
        String p = "quest.kingdomsatwar.chain.crypt";
        text.add(p + ".title", "The Restless Dead", "Die Unruhe der Toten");
        text.add(p + ".intro", "More dead walk the nights than ever before. Somewhere a crypt has awakened.",
                "In den Nächten wandeln mehr Tote als je zuvor. Irgendwo ist eine Gruft erwacht.");
        chapter(text, p + ".vigil", "The Vigil", "Totenwache",
                "Keep watch and send the dead back to their graves.",
                "Halte Wache und schicke die Toten zurück in ihre Gräber.",
                "The dead all come from one direction – from an old crypt.",
                "Die Toten kommen alle aus einer Richtung – aus einer alten Gruft.");
        chapter(text, p + ".crypt_king", "The Crypt King", "Der Gruftkönig",
                "Beneath a mausoleum sleeps the Crypt King, and the dead obey him. Wake him – and give him peace.",
                "Unter einem Mausoleum schläft der Gruftkönig, und die Toten gehorchen ihm. Wecke ihn – und gib ihm Frieden.",
                "The Crypt King has fallen. The crypt falls silent.",
                "Der Gruftkönig ist gefallen. In der Gruft wird es still.");
        text.add(p + ".crypt_king.goal", "Defeat the Crypt King", "Besiege den Gruftkönig");
        chapter(text, p + ".rest", "Eternal Rest", "Totenruhe",
                "The nights have grown quiet. Report to a guild herald.",
                "Die Nächte sind still geworden. Berichte einem Gildenherold.",
                "The guild lights a candle for the dead – and one for you.",
                "Die Gilde zündet eine Kerze für die Toten an – und eine für dich.");
    }

    private static void masters(HeroLang.Text text) {
        String p = "quest.kingdomsatwar.chain.masters";
        text.add(p + ".title", "The Masters' Call", "Der Ruf der Meister");
        text.add(p + ".intro", "The masters of the guild test only a few. Whoever passes has their name written in the guild's book.",
                "Die Meister der Gilde prüfen nur wenige. Wer besteht, dessen Name steht im Buch der Gilde.");
        chapter(text, p + ".steel", "Master Steel", "Meisterstahl",
                "Bring the masters mithril – for the blade they forge for your trial.",
                "Bring den Meistern Mithril – für die Klinge, die sie dir zur Prüfung schmieden.",
                "The masters weigh the mithril and nod. The trial begins.",
                "Die Meister wiegen das Mithril und nicken. Die Prüfung beginnt.");
        chapter(text, p + ".rune_warden", "The Rune Warden", "Der Runenwächter",
                "In a hall of the dwarves the Rune Warden keeps watch. Defeat it.",
                "In einer Halle der Zwerge wacht der Runenwächter. Bezwinge ihn.",
                "The runes go dark. One trial is passed.",
                "Die Runen verlöschen. Eine Prüfung ist bestanden.");
        text.add(p + ".rune_warden.goal", "Defeat the Rune Warden", "Bezwinge den Runenwächter");
        chapter(text, p + ".brood_mother", "The Brood Mother", "Die Brutmutter",
                "In a grotto full of webs lurks the Brood Mother. Defeat her as well.",
                "In einer Grotte voller Netze lauert die Brutmutter. Bezwinge auch sie.",
                "The brood scatters. The second trial is passed as well.",
                "Die Brut zerstreut sich. Auch die zweite Prüfung ist bestanden.");
        text.add(p + ".brood_mother.goal", "Defeat the Brood Mother", "Bezwinge die Brutmutter");
        chapter(text, p + ".master", "In the Guild's Book", "Im Buch der Gilde",
                "You have passed the trial. Return to a guild herald.",
                "Du hast die Prüfung bestanden. Kehre zu einem Gildenherold zurück.",
                "Your name stands in the guild's book – next to those of the great adventurers.",
                "Dein Name steht im Buch der Gilde – neben denen der großen Abenteurer.");
    }

    /** Ein Kapitel: Titel, was es erzählt (beim Beginn) und was geschah (wenn es erfüllt ist). */
    private static void chapter(HeroLang.Text text, String key, String titleEn, String titleDe, String textEn, String textDe, String doneEn,
                                String doneDe) {
        text.add(key + ".title", titleEn, titleDe);
        text.add(key + ".text", textEn, textDe);
        text.add(key + ".done", doneEn, doneDe);
    }
}
