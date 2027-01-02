package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zur Großen Krönung (seit 2.0). */
final class CrownLang {
    private CrownLang() {}

    private static void crown(WarLang.Text text, String key, String english, String deutsch) {
        text.add("crown.kingdomsatwar." + key, english, deutsch);
    }

    /** Dasselbe für einen König und für eine Königin. */
    private static void both(WarLang.Text text, String key, String king, String queen, String koenig, String koenigin) {
        crown(text, key, king, koenig);
        crown(text, key + ".female", queen, koenigin);
    }

    private static void says(WarLang.Text text, String who, String english, String deutsch) {
        crown(text, "talk." + who, "%s: “" + english + "”", "%s: „" + deutsch + "“");
    }

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.sky_show", "Fireworks", "Feuerwerk");
        text.add("entity.kingdomsatwar.canopy", "Royal Canopy", "Himmel des Königs");
        text.add("entity.kingdomsatwar.crown_flight", "Crown", "Krone");
        text.add("entity.kingdomsatwar.crown_feast", "Festival Square", "Festplatz");
        text.add("item.kingdomsatwar.royal_mantle", "Coronation Mantle", "Krönungsmantel");
        text.add("lore.kingdomsatwar.royal_mantle.1", "Red velvet and ermine, with a long train", "Roter Samt und Hermelin, mit langer Schleppe");
        text.add("lore.kingdomsatwar.royal_mantle.2", "Worn like a cloak", "Wird wie ein Umhang getragen");
        text.add("subtitles.kingdomsatwar.crown.rite", "Solemn music plays", "Feierliche Musik erklingt");
        text.add("subtitles.kingdomsatwar.crown.march", "A march plays", "Ein Marsch erklingt");
        text.add("subtitles.kingdomsatwar.crown.night", "Festive music plays", "Festliche Musik erklingt");

        // Was der Herold sagt
        crown(text, "line.1", "People of %s! Ladies and lords, envoys of the realms!", "Volk von %s! Edle Damen und Herren, Gesandte der Reiche!");
        both(text, "line.2", "%s came here with nothing but a banner – and gave us all a home.", "%s came here with nothing but a banner – and gave us all a home.",
                "%s kam mit nichts als einem Banner – und gab uns allen ein Zuhause.", "%s kam mit nichts als einem Banner – und gab uns allen ein Zuhause.");
        both(text, "line.castles", "%s castles opened their gates to him. No count laughs at his name any more.", "%s castles opened their gates to her. No count laughs at her name any more.",
                "%s Burgen öffneten ihm die Tore. Kein Graf lacht mehr über seinen Namen.", "%s Burgen öffneten ihr die Tore. Kein Graf lacht mehr über ihren Namen.");
        both(text, "line.castle", "A whole castle fell before him, and today its gates stand open to all.", "A whole castle fell before her, and today its gates stand open to all.",
                "Eine ganze Burg fiel vor ihm, und heute stehen ihre Tore allen offen.", "Eine ganze Burg fiel vor ihr, und heute stehen ihre Tore allen offen.");
        both(text, "line.houses", "%s proud houses have sworn him their loyalty.", "%s proud houses have sworn her their loyalty.",
                "%s stolze Häuser haben ihm die Treue geschworen.", "%s stolze Häuser haben ihr die Treue geschworen.");
        both(text, "line.house", "%s proud house has sworn him its loyalty.", "%s proud house has sworn her its loyalty.",
                "%s stolzes Haus hat ihm die Treue geschworen.", "%s stolzes Haus hat ihr die Treue geschworen.");
        both(text, "line.called", "The people call him %s – and the people are seldom wrong.", "The people call her %s – and the people are seldom wrong.",
                "Das Volk nennt ihn „%s“ – und das Volk irrt sich selten.", "Das Volk nennt sie „%s“ – und das Volk irrt sich selten.");
        both(text, "line.town", "%s souls live within his walls, and none goes to bed hungry.", "%s souls live within her walls, and none goes to bed hungry.",
                "%s Seelen leben in seinen Mauern, und keine geht hungrig zu Bett.", "%s Seelen leben in ihren Mauern, und keine geht hungrig zu Bett.");
        crown(text, "line.4", "So bring in the crown!", "So bringt die Krone herein!");
        crown(text, "line.5", "Take this crown – and wear it for us all.", "Nimm diese Krone – und trag sie für uns alle.");
        both(text, "line.6", "Rise for King %s! Long live the King!", "Rise for Queen %s! Long live the Queen!", "Erhebt euch für König %s! Lang lebe der König!", "Erhebt euch für Königin %s! Lang lebe die Königin!");
        both(text, "title", "Long live King %s!", "Long live Queen %s!", "Lang lebe König %s!", "Lang lebe Königin %s!");
        crown(text, "subtitle", "%s celebrates", "%s feiert");
        crown(text, "film", "Coronation", "Krönung");
        crown(text, "film.title", "Long live %s!", "Lang lebe %s!");
        crown(text, "film.skip", "Space: see it with your own eyes", "Leertaste: mit eigenen Augen sehen");

        // Einladung und Hindernisse
        crown(text, "invite", "Your town never gave you a proper coronation. Today would be a good day for it.", "Deine Stadt hat dich nie richtig gekrönt. Heute wäre ein guter Tag dafür.");
        crown(text, "invite.year", "A year has passed since you were crowned. Your town would love to celebrate it.", "Ein Jahr ist vergangen, seit du gekrönt wurdest. Deine Stadt möchte das feiern.");
        crown(text, "invite.click", "[Begin the coronation]", "[Krönung beginnen]");
        crown(text, "invite.tip", "Stay on the throne and click here", "Bleib auf dem Thron sitzen und klick hier");
        crown(text, "again.not_crowned", "You are not a king yet. Sit down on your throne to learn what is missing.", "Du bist noch kein König. Setz dich auf deinen Thron, dann erfährst du, was dir fehlt.");
        crown(text, "again.running", "Your coronation is already under way.", "Deine Krönung ist schon im Gang.");
        crown(text, "again.wait", "The next coronation feast is in %s days.", "Das nächste Krönungsfest ist in %s Tagen.");
        crown(text, "again.sit", "Sit down on the throne in your throne hall first.", "Setz dich zuerst auf den Thron in deinem Thronsaal.");

        // Der Zug durch die Stadt
        crown(text, "envoy", "%1$s of %2$s", "%1$s aus %2$s");
        crown(text, "walk", "The gates are open: lead your procession through %s and then to your banner.", "Die Tore stehen offen: Führ deinen Zug durch %s und dann zu deinem Banner.");
        crown(text, "mantle", "The tailors of %s lay a coronation mantle around your shoulders.", "Die Schneider von %s legen dir einen Krönungsmantel um die Schultern.");
        crown(text, "bar", "Coronation procession through %s", "Krönungszug durch %s");
        crown(text, "bar.banner", "On to the banner of %s!", "Auf zum Banner von %s!");
        crown(text, "bar.feast", "%s cheers", "%s jubelt");
        crown(text, "scattered", "The procession has lost you. You are crowned all the same.", "Der Zug hat dich verloren. Gekrönt bist du trotzdem.");
        both(text, "arrived", "Three cheers for King %s!", "Three cheers for Queen %s!", "Hoch lebe König %s!", "Hoch lebe Königin %s!");
        crown(text, "arrived.sub", "All of %s is on its feet", "Ganz %s ist auf den Beinen");
        crown(text, "gifts", "The envoys present their gifts:", "Die Gesandten überreichen ihre Geschenke:");
        crown(text, "gift", "%1$s: %2$s and %3$s × %4$s", "%1$s: %2$s und %3$s × %4$s");
        crown(text, "gift.coins", "%1$s: %2$s", "%1$s: %2$s");
        crown(text, "done", "Now there is dancing and games at the banner. Be here again at nightfall: then the sky will burn!",
                "Am Banner wird jetzt getanzt und gespielt. Sei bei Einbruch der Nacht wieder hier: Dann brennt der Himmel!");
        crown(text, "night", "All of %s stands at the banner and looks up: the great fireworks begin.", "Ganz %s steht am Banner und schaut nach oben: Das große Feuerwerk beginnt.");

        // Wen man anspricht
        says(text, "noble", "A great day for us all.", "Ein großer Tag für uns alle.");
        says(text, "guard", "I only have eyes for the crown.", "Ich habe nur Augen für die Krone.");
        says(text, "page", "It is much heavier than it looks!", "Sie ist viel schwerer, als sie aussieht!");
        says(text, "herald", "My voice will have to last until midnight.", "Meine Stimme muss heute bis Mitternacht halten.");
        says(text, "bearer", "Please, no running today!", "Bitte heute nicht rennen!");
        says(text, "folk", "I saw the crown! From this close!", "Ich habe die Krone gesehen! Von ganz nah!");

        // Befehl
        text.add("command.kingdomsatwar.crown.on", "The coronation begins.", "Die Krönung beginnt.");
        text.add("command.kingdomsatwar.crown.night", "The great fireworks are about to begin.", "Gleich beginnt das große Feuerwerk.");
        text.add("command.kingdomsatwar.crown.off", "The coronation is over.", "Die Krönung ist vorbei.");
        text.add("command.kingdomsatwar.crown.no_town", "You need a settlement with a banner.", "Dafür brauchst du eine Siedlung mit einem Banner.");
    }
}
