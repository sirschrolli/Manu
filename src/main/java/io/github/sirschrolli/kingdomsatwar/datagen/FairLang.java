package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Dorffest mit Tanz und Spielen (seit 2.0). */
final class FairLang {
    private FairLang() {}

    private static void fair(WarLang.Text text, String key, String english, String deutsch) {
        text.add("fair.kingdomsatwar." + key, english, deutsch);
    }

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.reveller", "Reveller", "Festgast");
        text.add("entity.kingdomsatwar.fair_prop", "Fairground Game", "Festspiel");
        text.add("entity.kingdomsatwar.horseshoe", "Horseshoe", "Hufeisen");
        text.add("item.kingdomsatwar.horseshoe", "Horseshoe", "Hufeisen");
        text.add("lore.kingdomsatwar.horseshoe.1", "Hold, aim and let go", "Ausholen, zielen, loslassen");
        text.add("item.kingdomsatwar.flower_wreath", "Flower Wreath", "Blumenkranz");
        text.add("lore.kingdomsatwar.flower_wreath.1", "First prize in the sack race – worn on the head", "Der Preis beim Sackhüpfen – auf dem Kopf zu tragen");
        text.add("item.kingdomsatwar.gingerbread_heart", "Gingerbread Heart", "Lebkuchenherz");
        text.add("lore.kingdomsatwar.gingerbread_heart.1", "Almost too pretty to eat", "Fast zu schön zum Essen");
        text.add("subtitles.kingdomsatwar.fair.dance", "Dance music plays", "Musik spielt zum Tanz");
        text.add("subtitles.kingdomsatwar.fair.ball", "Ballroom music plays", "Musik spielt zum Ball");

        fair(text, "prize", "You have won: %1$s and %2$s", "Du hast gewonnen: %1$s und %2$s");
        fair(text, "artist", "%s bows without dropping a thing", "%s verneigt sich, ohne dass etwas herunterfällt");

        // Der Reigen
        fair(text, "dance.next", "You are in for the next dance", "Beim nächsten Tanz bist du dabei");
        fair(text, "dance.not", "You will sit this one out", "Diesen Tanz lässt du aus");
        fair(text, "dance.soon", "They are lining up. You too!", "Alle stellen sich auf. Du auch!");
        fair(text, "dance.full", "The ring is full", "Der Kreis ist voll");
        fair(text, "dance.join", "Just let them lead you! Sneak to stop", "Lass dich einfach mitziehen! Schleichen: aufhören");
        fair(text, "dance.done", "What a dance! You feel light on your feet", "Was für ein Tanz! Du fühlst dich ganz leicht");

        // Hau den Lukas
        fair(text, "striker", "High Striker", "Hau den Lukas");
        fair(text, "striker.how", "Hit it when the firefly is right at the top!", "Hau drauf, wenn das Glühwürmchen ganz oben ist!");
        fair(text, "striker.0", "The chicken next to you laughs", "Das Huhn neben dir lacht");
        fair(text, "striker.1", "A gentle tap", "Ein zartes Klopfen");
        fair(text, "striker.2", "Not bad for a page", "Für einen Knappen nicht übel");
        fair(text, "striker.3", "Like a smith! Almost", "Wie ein Schmied! Fast");
        fair(text, "striker.4", "So close! A hand's breadth short", "So knapp! Eine Handbreit fehlt");
        fair(text, "striker.5", "DING! Strong as a bear!", "DING! Stark wie ein Bär!");

        // Sackhüpfen
        fair(text, "sacks", "Sack Race", "Sackhüpfen");
        fair(text, "sacks.signed", "You are in! Click again to start right away", "Du bist dabei! Noch einmal anklicken: sofort los");
        fair(text, "sacks.soon", "The race starts in %s", "Gleich geht es los: %s");
        fair(text, "sacks.busy", "A race is on. Wait for the next one", "Gerade läuft ein Rennen. Warte auf das nächste");
        fair(text, "sacks.full", "All lanes are taken", "Alle Bahnen sind besetzt");
        fair(text, "sacks.go", "Hop! Jump when the marker is in the green", "Hopp! Spring, wenn der Zeiger im Grünen ist");
        fair(text, "sacks.place", "Place %1$s of %2$s in %3$s seconds", "Platz %1$s von %2$s in %3$s Sekunden");
        fair(text, "sacks.out", "You climb out of the sack", "Du steigst aus dem Sack");

        // Hufeisenwerfen
        fair(text, "horseshoes", "Horseshoes", "Hufeisenwerfen");
        fair(text, "horseshoes.how", "Three throws at the stake. Hold, aim, let go!", "Drei Würfe auf den Pflock. Ausholen, zielen, loslassen!");
        fair(text, "horseshoes.hands", "Your pockets are full", "Deine Taschen sind voll");
        fair(text, "horseshoes.line", "Stay behind the line!", "Bleib hinter der Linie!");
        fair(text, "horseshoes.0", "Wide of the mark. Points: %1$s, throws left: %2$s", "Weit daneben. Punkte: %1$s, noch %2$s Würfe");
        fair(text, "horseshoes.1", "Close! Points: %1$s, throws left: %2$s", "In der Nähe! Punkte: %1$s, noch %2$s Würfe");
        fair(text, "horseshoes.2", "Very close! Points: %1$s, throws left: %2$s", "Ganz nah! Punkte: %1$s, noch %2$s Würfe");
        fair(text, "horseshoes.3", "A ringer! Points: %1$s, throws left: %2$s", "Am Pflock! Punkte: %1$s, noch %2$s Würfe");
        fair(text, "horseshoes.good", "%s points! Everybody claps", "%s Punkte! Alle klatschen");
        fair(text, "horseshoes.end", "%s points. Five would win a prize", "%s Punkte. Ab fünf gibt es einen Preis");

        // Wettessen
        fair(text, "pies", "Pie-Eating Contest", "Wettessen");
        fair(text, "pies.signed", "You are in! Click again to start right away", "Du bist dabei! Noch einmal anklicken: sofort los");
        fair(text, "pies.full", "All plates are taken", "Alle Teller sind vergeben");
        fair(text, "pies.go", "Eat! Click as fast as you can", "Iss! Klick, so schnell du kannst");
        fair(text, "pies.left", "Pies: %1$s of %2$s  %3$s", "Kuchen: %1$s von %2$s  %3$s");
        fair(text, "pies.won", "Three pies in %s seconds! Nobody eats faster", "Drei Kuchen in %s Sekunden! Niemand isst schneller");
        fair(text, "pies.lost", "%s was faster. You are full all the same", "%s war schneller. Satt bist du trotzdem");
    }
}
