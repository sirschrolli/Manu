package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Alle Texte der Hauptgeschichte an einem Ort (seit 1.0 Beta 17): was der Erzähler spricht und vorliest ({@link NarrationTexts}, auch die
 * Seiten der Chronik), dazu hier die Namen und Ziele der Kapitel und die Hinweise, wohin es geht und was noch verschlossen ist.
 *
 * <p>Der rote Faden: Nyxar, der Schattendrache, ließ sich nicht töten, nur einsperren – sechs Drachen tragen das Siegel in ihren Herzen.
 * Die Dunkelheit, die hindurchsickert, hat sie zu Bestien gemacht und lässt das Siegel zerfallen. Bricht es von selbst, geht die Welt in
 * einer Nacht unter. Darum befreit der Spieler die Drachen, bringt ihre Splitter zum Siegelkreis, öffnet das Tor mit eigener Hand und
 * besiegt Nyxar. Dafür braucht er ein Königreich und ein Heer. Nyxars Herz führt weiter: in die Leere zum letzten König einer
 * verschlungenen Welt, in den Abgrund zum Weltenfresser, der sie verschlang, und zum Schöpfer, der wissen will, wer da Welten rettet.
 *
 * <p>Jedes Kapitel sagt in {@code .goal} mit einem Satz, was als Nächstes zu tun ist, und öffnet sich erst nach dem davor
 * ({@code story.StoryGate}).
 */
final class StoryTexts {
    /** Nimmt einen Text auf: Schlüssel, Englisch, Deutsch. */
    interface Sink {
        void text(String key, String english, String deutsch);
    }

    private StoryTexts() {}

    static void add(Sink out) {
        NarrationTexts.add(out);
        chapters(out);
        goals(out);
        gates(out);
    }

    /** Name des Kapitels (Titelkarte), Kurzname (Verzeichnis der Chronik), Ziel und eine Zeile für den Fall, dass der Erzähler schweigt. */
    private static void chapter(Sink out, String id, String nameEn, String nameDe, String shortEn, String shortDe, String goalEn, String goalDe,
            String cardEn, String cardDe) {
        String key = "chapter.kingdomsatwar." + id;
        out.text(key, nameEn, nameDe);
        out.text(key + ".short", shortEn, shortDe);
        if (!goalEn.isEmpty()) {
            out.text(key + ".goal", goalEn, goalDe);
        }
        out.text(key + ".card", cardEn, cardDe);
    }

    private static void chapters(Sink out) {
        out.text("gui.kingdomsatwar.chronicle.title", "Chronicle of the Seal", "Chronik des Siegels");
        out.text("chapter.kingdomsatwar.label", "Chapter %s", "Kapitel %s");
        out.text("chapter.kingdomsatwar.label.prolog", "Prologue", "Prolog");
        out.text("chapter.kingdomsatwar.label.epilog", "Epilogue", "Epilog");
        out.text("chapter.kingdomsatwar.goal", "Your goal: %s", "Dein Ziel: %s");
        chapter(out, "prolog", "The Seal", "Das Siegel", "The Seal", "Das Siegel", "", "",
                "They could not kill him. So they locked him away.", "Töten konnten sie ihn nicht. Also sperrten sie ihn ein.");
        chapter(out, "kingdom", "A New Kingdom", "Ein neues Königreich", "The Kingdom", "Das Königreich",
                "Found a settlement and hire your first follower", "Gründe eine Siedlung und heuere deinen ersten Getreuen an",
                "No one defeats six dragons alone.", "Niemand bezwingt sechs Drachen allein.");
        chapter(out, "chronicle", "The Ring of Six Stones", "Der Kreis der sechs Steine", "The Six Stones", "Die sechs Steine",
                "Find the Seal Circle – the Chronicle (%s) shows you the way", "Finde den Siegelkreis – die Chronik (%s) zeigt dir den Weg",
                "Where the Seal was forged, it must also end.", "Wo das Siegel geschmiedet wurde, muss es auch enden.");
        String[][] ordinals = {{"First", "erste"}, {"Second", "zweite"}, {"Third", "dritte"}, {"Fourth", "vierte"}, {"Fifth", "fünfte"},
                {"Sixth", "sechste"}};
        String[][] left = {{"Six dragons carry", "Sechs Drachen tragen"}, {"Five dragons still carry", "Fünf Drachen tragen noch"},
                {"Four dragons still carry", "Vier Drachen tragen noch"}, {"Three dragons still carry", "Drei Drachen tragen noch"},
                {"Two dragons still carry", "Zwei Drachen tragen noch"}, {"One dragon still carries", "Ein Drache trägt noch"}};
        for (int i = 0; i < 6; i++) {
            String name = "The " + ordinals[i][0] + " Dragon";
            String nameDe = "Der " + ordinals[i][1] + " Drache";
            chapter(out, "dragon_" + (i + 1), name, nameDe, name, nameDe,
                    i == 0 ? "Free the first dragon – the dragon compass points to its nest" : "Take the shard to the Seal Circle and free the next dragon",
                    i == 0 ? "Befreie den ersten Drachen – der Drachenkompass zeigt auf sein Nest"
                            : "Bring den Splitter in den Siegelkreis und befreie den nächsten Drachen",
                    left[i][0] + " the burden of the Seal.", left[i][1] + " die Last des Siegels.");
        }
        out.text("chapter.kingdomsatwar.dragons", "The Six Dragons", "Die sechs Drachen");
        out.text("chapter.kingdomsatwar.dragons.short", "The Six Dragons", "Die sechs Drachen");
        chapter(out, "seal", "The Gate", "Das Tor", "The Gate", "Das Tor",
                "Step through the Shadow Gate in the Seal Circle", "Schreite durch das Schattentor im Siegelkreis",
                "Broken by your hand, not by his.", "Gebrochen durch deine Hand, nicht durch seine.");
        chapter(out, "nyxar", "The Shadow World", "Die Schattenwelt", "The Shadow World", "Die Schattenwelt",
                "Find the Shadow Citadel and defeat Nyxar", "Finde die Schattenzitadelle und besiege Nyxar",
                "Somewhere in the darkness, Nyxar waits.", "Irgendwo in der Dunkelheit wartet Nyxar.");
        chapter(out, "crown", "The Crown", "Die Krone", "The Crown", "Die Krone",
                "Be crowned on the throne of your own city", "Lass dich auf dem Thron deiner eigenen Stadt krönen",
                "Your people have found a hero.", "Dein Volk hat einen Helden gefunden.");
        chapter(out, "void", "The Void", "Die Leere", "The Void", "Die Leere",
                "Open a rift with the Heart of Shadows and find the Shattered King",
                "Öffne mit dem Herz der Schatten einen Riss und finde den Zerbrochenen König",
                "The Heart of Shadows calls.", "Das Herz der Schatten ruft.");
        chapter(out, "abyss", "The Abyss", "Der Abgrund", "The Abyss", "Der Abgrund",
                "Travel to the Abyss and defeat the World-Eater", "Reise in den Abgrund und besiege den Weltenfresser",
                "One world it has already devoured.", "Eine Welt hat er schon verschlungen.");
        chapter(out, "creator", "The Creator", "Der Schöpfer", "The Creator", "Der Schöpfer",
                "Lay the spark in an Altar of the Creator", "Lege den Funken in einen Altar des Schöpfers",
                "He wishes to see who saves his worlds.", "Er will sehen, wer seine Welten rettet.");
        chapter(out, "end", "The End of the Chronicle", "Das Ende der Chronik", "The End", "Das Ende", "", "",
                "The next pages are yours.", "Die nächsten Seiten gehören dir.");
        out.text("chapter.kingdomsatwar.card.fallen", "%s is free. A monolith awaits the shard.", "%s ist frei. Ein Monolith wartet auf den Splitter.");
    }

    private static void goals(Sink out) {
        out.text("chronicle.kingdomsatwar.goals", "Goals", "Ziele");
        String goal = "chronicle.kingdomsatwar.goal.";
        out.text(goal + "town", "Found your settlement with a town banner", "Gründe deine Siedlung mit einem Stadtbanner");
        out.text(goal + "recruit", "Hire your first citizen or soldier", "Heuere deinen ersten Bürger oder Soldaten an");
        out.text(goal + "read", "Read the chronicle (key %s)", "Lies die Chronik (Taste %s)");
        out.text(goal + "find_circle", "Find the Seal Circle", "Finde den Siegelkreis");
        out.text(goal + "defeat", "Free the six dragons (%s/6)", "Befreie die sechs Drachen (%s/6)");
        out.text(goal + "insert", "Place the seal shards in their monoliths (%s/6)", "Setze die Siegelsplitter in ihre Monolithen (%s/6)");
        out.text(goal + "enter_shadow", "Step through the Shadow Gate", "Schreite durch das Schattentor");
        out.text(goal + "nyxar", "Defeat Nyxar in the Shadow Citadel", "Besiege Nyxar in der Schattenzitadelle");
        out.text(goal + "crown", "Sit down on your throne and be crowned", "Setz dich auf deinen Thron und lass dich krönen");
        out.text(goal + "enter_void", "Travel to the Void with the Heart of Shadows", "Reise mit dem Herz der Schatten in die Leere");
        out.text(goal + "king", "Defeat the Shattered King", "Besiege den Zerbrochenen König");
        out.text(goal + "enter_abyss", "Step through the rift behind his throne into the Abyss", "Tritt durch den Riss hinter seinem Thron in den Abgrund");
        out.text(goal + "eater", "Defeat the World-Eater", "Besiege den Weltenfresser");
        out.text(goal + "creator", "Call the Creator with the spark and stand your ground", "Rufe den Schöpfer mit dem Funken und bestehe vor ihm");

        // für Freunde, die in derselben Welt spielen (seit 1.1)
        String hint = "chronicle.kingdomsatwar.hint.";
        out.text(hint + "rule_together", "You can also rule with a friend: at their banner, under “Council”, they can appoint you co-ruler.",
                "Du kannst auch bei einem Freund mitregieren: An seinem Banner kann er dich unter „Rat“ zum Mitregenten ernennen.");
        out.text(hint + "friend_crowned", "Only the founder of a settlement can be crowned. Once a friend wears the crown, step through the rift into the "
                        + "Void with them: your story goes on there as well.",
                "Gekrönt wird nur, wer selbst eine Siedlung gegründet hat. Ist ein Freund gekrönt, dann tritt mit ihm durch den Riss in die Leere: "
                        + "Dort geht die Geschichte auch für dich weiter.");

        String next = "chronicle.kingdomsatwar.next.";
        out.text(next + "shard", "Next: take the shard to its monolith in the Seal Circle.", "Als Nächstes: Bring den Splitter zu seinem Monolithen im Siegelkreis.");
        out.text(next + "dragon", "Closest by: %s, about %s blocks to the %s.", "Am nächsten liegt: %s, etwa %s Blöcke im %s.");
        out.text(next + "here", "Very close by: %s.", "Ganz in der Nähe: %s.");

        String target = "chronicle.kingdomsatwar.target.";
        out.text(target + "nyxar.here", "The Shadow Citadel lies right before you.", "Die Schattenzitadelle liegt direkt vor dir.");
        out.text(target + "nyxar.distance", "The Shadow Citadel lies about %s blocks to the %s.", "Die Schattenzitadelle liegt etwa %s Blöcke im %s.");
        out.text(target + "nyxar.unknown", "Only in the Shadow World can the chronicle show you the way to the citadel.",
                "Erst in der Schattenwelt kann dir die Chronik den Weg zur Zitadelle zeigen.");
        out.text(target + "void.here", "The throne of the last king lies right before you.", "Der Thron des letzten Königs liegt direkt vor dir.");
        out.text(target + "void.distance", "The throne of the last king drifts about %s blocks to the %s.",
                "Der Thron des letzten Königs schwebt etwa %s Blöcke im %s.");
        out.text(target + "void.unknown", "Only in the Void can the chronicle show you the way to the throne.",
                "Erst in der Leere kann dir die Chronik den Weg zum Thron zeigen.");
        out.text(target + "abyss.here", "The maw of worlds lies right before you.", "Der Schlund der Welten liegt direkt vor dir.");
        out.text(target + "abyss.distance", "The maw of worlds gapes about %s blocks to the %s.", "Der Schlund der Welten klafft etwa %s Blöcke im %s.");
        out.text(target + "abyss.unknown", "Only in the Abyss can the chronicle show you the way to the World-Eater.",
                "Erst im Abgrund kann dir die Chronik den Weg zum Weltenfresser zeigen.");
    }

    /** Die Schranken der Geschichte: was zuerst zu tun ist (%s = Taste der Chronik). */
    private static void gates(Sink out) {
        String gate = "story.kingdomsatwar.gate.";
        out.text(gate + "circle", "The stones are silent. First build your kingdom: found a settlement and hire your first follower. (Chronicle: %s)",
                "Die Steine schweigen. Zuerst braucht es dein Königreich: Gründe eine Siedlung und heuere deinen ersten Getreuen an. (Chronik: %s)");
        out.text(gate + "dragons", "Nothing can wake this dragon yet. First find the Seal Circle – the Chronicle (%s) shows you the way.",
                "Noch kann nichts diesen Drachen wecken. Finde zuerst den Siegelkreis – die Chronik (%s) zeigt dir den Weg.");
        out.text(gate + "void", "The Heart of Shadows obeys only a crowned head. First be crowned in your own city. (Chronicle: %s)",
                "Das Herz der Schatten gehorcht nur einem gekrönten Haupt. Lass dich zuerst in deiner eigenen Stadt krönen. (Chronik: %s)");
        out.text(gate + "creator", "The altar remains silent as long as the World-Eater lives. Defeat it in the Abyss. (Chronicle: %s)",
                "Der Altar schweigt, solange der Weltenfresser lebt. Besiege ihn im Abgrund. (Chronik: %s)");
        out.text("message.kingdomsatwar.story.remembered_circle",
                "Your kingdom stands. Now you remember the six stones: that is where the shards of the Seal belong.",
                "Dein Königreich steht. Nun erinnerst du dich an die sechs Steine: Dorthin gehören die Splitter des Siegels.");
    }
}
