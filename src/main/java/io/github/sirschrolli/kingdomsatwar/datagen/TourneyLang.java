package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu den Ritterturnieren (3.0.5): Schranke, Tafel, Turnierritter, Tjost, Herold, Rangliste und das Fenster der Tafel. */
final class TourneyLang {
    private TourneyLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.tilt", "Tilt Barrier", "Turnierschranke");
        text.add("lore.kingdomsatwar.tilt.1", "A straight row of at least 16 makes the lists", "Eine gerade Reihe aus mindestens 16 ergibt die Schranken");
        text.add("lore.kingdomsatwar.tilt.2", "The knights ride with the barrier on their left", "Die Ritter reiten, die Schranke zur Linken");
        text.add("block.kingdomsatwar.tourney_board", "Tournament Board", "Turniertafel");
        text.add("lore.kingdomsatwar.tourney_board.1", "Place it beside the lists", "Neben die Schranken stellen");
        text.add("lore.kingdomsatwar.tourney_board.2", "Ranking, entry and prize money", "Rangliste, Meldung und Preisgeld");
        text.add("entity.kingdomsatwar.tourney_knight", "Tournament Knight", "Turnierritter");
        text.add("tourney.kingdomsatwar.knight_name", "%s of %s", "%s von %s");
        text.add("tourney.kingdomsatwar.knight_says.0", "%s: »May the better knight win!«", "%s: „Möge der Bessere gewinnen!“");
        text.add("tourney.kingdomsatwar.knight_says.1", "%s: »For honour and glory!«", "%s: „Für Ehre und Ruhm!“");
        text.add("tourney.kingdomsatwar.knight_says.2", "%s: »Mind your lance, friend.«", "%s: „Achte auf deine Lanze, Freund.“");
        text.add("tourney.kingdomsatwar.knight_says.3", "%s: »My horse grows restless – let us ride!«", "%s: „Mein Ross wird unruhig – reiten wir!“");

        // Bereit machen
        text.add("tourney.kingdomsatwar.hint.mount", "Mount your horse", "Steig auf dein Pferd");
        text.add("tourney.kingdomsatwar.hint.lance", "Take your lance in hand", "Nimm die Lanze zur Hand");
        text.add("tourney.kingdomsatwar.hint.end", "Ride to the %s end of the lists", "Reite ans %s Ende der Schranken");
        text.add("tourney.kingdomsatwar.hint.beside", "Line up beside the barrier", "Stell dich neben die Schranke");
        text.add("tourney.kingdomsatwar.hint.back", "Back to your end!", "Zurück an dein Ende!");
        text.add("tourney.kingdomsatwar.dir.north", "northern", "nördliche");
        text.add("tourney.kingdomsatwar.dir.south", "southern", "südliche");
        text.add("tourney.kingdomsatwar.dir.west", "western", "westliche");
        text.add("tourney.kingdomsatwar.dir.east", "eastern", "östliche");
        text.add("tourney.kingdomsatwar.pass_title", "Pass %s", "Gang %s");
        text.add("tourney.kingdomsatwar.go", "Charge!", "Los!");

        // Treffer
        text.add("tourney.kingdomsatwar.hit.on_foot", "Only a thrust from the saddle counts", "Nur ein Stoß aus dem Sattel zählt");
        text.add("tourney.kingdomsatwar.hit.weak", "Too slow – the thrust does not count", "Zu langsam – der Stoß zählt nicht");
        text.add("tourney.kingdomsatwar.hit.shield", "On the shield! +1", "Am Schild! +1");
        text.add("tourney.kingdomsatwar.hit.broken", "Lance broken! +2", "Lanze gebrochen! +2");
        text.add("tourney.kingdomsatwar.hit.helm", "On the helm! +2", "Am Helm! +2");
        text.add("tourney.kingdomsatwar.hit.master", "Master thrust – lance broken on the helm! +3", "Meisterstoß – am Helm gebrochen! +3");
        text.add("tourney.kingdomsatwar.knight_unhorsed", "%s is out of the saddle!", "%s fliegt aus dem Sattel!");
        text.add("tourney.kingdomsatwar.struck.miss", "%s misses you", "%s verfehlt dich");
        text.add("tourney.kingdomsatwar.struck.1", "%s strikes your shield: +%s", "%s trifft dich am Schild: +%s");
        text.add("tourney.kingdomsatwar.struck.2", "%s breaks a lance on you: +%s", "%s bricht die Lanze an dir: +%s");
        text.add("tourney.kingdomsatwar.struck.3", "%s strikes your helm: +%s", "%s trifft dich am Helm: +%s");
        text.add("tourney.kingdomsatwar.struck.shield", "The lance of %s glances off your shield: +%s",
                "Die Lanze von %s gleitet an deinem Schild ab: +%s");
        text.add("tourney.kingdomsatwar.unhorsed", "Out of the saddle!", "Aus dem Sattel gehoben!");
        text.add("tourney.kingdomsatwar.unhorsed.by", "%s wins the joust", "%s gewinnt die Tjost");
        text.add("tourney.kingdomsatwar.pass_summary", "Pass %s: you %s · %s %s – total %s : %s",
                "Gang %s: du %s · %s %s – Stand %s : %s");
        text.add("tourney.kingdomsatwar.victory", "Victory!", "Sieg!");
        text.add("tourney.kingdomsatwar.defeat", "Defeat", "Niederlage");
        text.add("tourney.kingdomsatwar.score", "%s : %s against %s", "%s : %s gegen %s");
        text.add("tourney.kingdomsatwar.bar", "⚔ Round %s · Pass %s – You %s : %s %s", "⚔ Runde %s · Gang %s – Du %s : %s %s");

        // der Herold
        text.add("tourney.kingdomsatwar.herald.start", "The tournament begins! %s rides against three knights of the realms.",
                "Das Turnier beginnt! %s reitet gegen drei Ritter der Reiche.");
        text.add("tourney.kingdomsatwar.herald.enter", "Round %s: %s rides into the lists.", "Runde %s: %s reitet in die Schranken.");
        text.add("tourney.kingdomsatwar.herald.final", "The final! %2$s rides into the lists.", "Das Finale! %2$s reitet in die Schranken.");
        text.add("tourney.kingdomsatwar.herald.won", "%s defeats %s, %s : %s!", "%s besiegt %s mit %s : %s!");
        text.add("tourney.kingdomsatwar.herald.unhorse", "%s lifts %s out of the saddle!", "%s hebt %s aus dem Sattel!");
        text.add("tourney.kingdomsatwar.herald.judges", "Still level after %s passes – the judges decide for %s.",
                "Nach %s Gängen noch immer gleich – die Richter entscheiden für %s.");
        text.add("tourney.kingdomsatwar.herald.champion", "%s wins the tournament and %s!", "%s gewinnt das Turnier und %s!");
        text.add("tourney.kingdomsatwar.herald.runner_up", "%s reached the final and receives %s.", "%s hat das Finale erreicht und erhält %s.");
        text.add("tourney.kingdomsatwar.herald.out", "%s is out of the tournament.", "%s scheidet aus dem Turnier aus.");
        text.add("tourney.kingdomsatwar.herald.forfeit", "%s has left the lists – the tournament is over.",
                "%s hat die Schranken verlassen – das Turnier ist aus.");
        text.add("tourney.kingdomsatwar.aborted.board", "The tournament board is gone – the tournament is over.",
                "Die Turniertafel ist fort – das Turnier ist aus.");
        text.add("tourney.kingdomsatwar.aborted.lists", "The barrier is broken – the tournament is over.",
                "Die Schranke ist zerbrochen – das Turnier ist aus.");

        // melden
        text.add("tourney.kingdomsatwar.joined", "You are entered! Ride to the lists.", "Du bist gemeldet! Reite zu den Schranken.");
        text.add("tourney.kingdomsatwar.gave_up", "You give up the tournament.", "Du gibst das Turnier auf.");
        text.add("tourney.kingdomsatwar.refused.riding", "You are already riding in this tournament.", "Du reitest schon in diesem Turnier.");
        text.add("tourney.kingdomsatwar.refused.running", "Someone is already riding in these lists.", "In diesen Schranken reitet schon jemand.");
        text.add("tourney.kingdomsatwar.refused.not_riding", "You are not riding in this tournament.", "Du reitest nicht in diesem Turnier.");
        text.add("tourney.kingdomsatwar.refused.no_lists", "No barrier near the board – build a straight row of at least %s tilt barriers.",
                "Keine Schranken bei der Tafel – setz eine gerade Reihe aus mindestens %s Turnierschranken.");
        text.add("tourney.kingdomsatwar.refused.short", "The barrier is too short (%s of at least %s).",
                "Die Schranke ist zu kurz (%s von mindestens %s).");
        text.add("tourney.kingdomsatwar.refused.long", "The barrier is too long (%s of at most %s).",
                "Die Schranke ist zu lang (%s von höchstens %s).");
        text.add("tourney.kingdomsatwar.refused.blocked", "The lists are not clear (at %s %s %s).", "Die Bahn ist nicht frei (bei %s %s %s).");
        text.add("tourney.kingdomsatwar.refused.today", "You have already ridden a tournament today – come back tomorrow.",
                "Du bist heute schon ein Turnier geritten – komm morgen wieder.");
        text.add("tourney.kingdomsatwar.refused.poor", "The entry fee is %s.", "Das Startgeld beträgt %s.");
        text.add("tourney.kingdomsatwar.refused.feud", "Too few knights will come – too many realms are at war with you.",
                "Zu wenige Ritter kommen – zu viele Reiche liegen mit dir im Krieg.");

        // das Fenster
        text.add("gui.kingdomsatwar.tourney.title", "Tournament", "Ritterturnier");
        text.add("gui.kingdomsatwar.tourney.subtitle", "The herald's board", "Tafel des Herolds");
        text.add("gui.kingdomsatwar.tourney.riding", "You are riding!", "Du reitest!");
        text.add("gui.kingdomsatwar.tourney.status.running", "Round %s: %s against %s (%s : %s)", "Runde %s: %s gegen %s (%s : %s)");
        text.add("gui.kingdomsatwar.tourney.status.no_lists", "No tilt barrier near the board – build a straight row of at least 16.",
                "Keine Schranken bei der Tafel – setz eine gerade Reihe aus mindestens 16.");
        text.add("gui.kingdomsatwar.tourney.status.lists", "The lists: %s barriers, the lanes are clear", "Die Schranken: %s Stück, die Bahn ist frei");
        text.add("gui.kingdomsatwar.tourney.status.lists_bad", "The lists: %s barriers – not ready yet", "Die Schranken: %s Stück – noch nicht bereit");
        text.add("gui.kingdomsatwar.tourney.rules", "The joust", "So geht die Tjost");
        text.add("gui.kingdomsatwar.tourney.rule.0", "Mounted, lance lowered (hold the key)", "Zu Pferd, die Lanze eingelegt (Taste halten)");
        text.add("gui.kingdomsatwar.tourney.rule.1", "Shield 1 · lance broken 2 · helm +1", "Schild 1 · Lanze gebrochen 2 · Helm +1");
        text.add("gui.kingdomsatwar.tourney.rule.2", "Three passes – whoever falls, loses", "Drei Gänge – wer fällt, verliert");
        text.add("gui.kingdomsatwar.tourney.rule.3", "A shield in your other hand protects", "Ein Schild in der anderen Hand schützt");
        text.add("gui.kingdomsatwar.tourney.fee", "Entry fee", "Startgeld");
        text.add("gui.kingdomsatwar.tourney.prize", "Prize", "Preisgeld");
        text.add("gui.kingdomsatwar.tourney.runner_up", "Final lost: entry fee back", "Finale verloren: Startgeld zurück");
        text.add("gui.kingdomsatwar.tourney.own_rank", "Your rank: %s of %s · fame %s", "Dein Rang: %s von %s · Ruhm %s");
        text.add("gui.kingdomsatwar.tourney.unranked", "You have never ridden in the lists.", "Du bist noch nie in den Schranken geritten.");
        text.add("gui.kingdomsatwar.tourney.join", "Enter the tournament", "Zum Turnier melden");
        text.add("gui.kingdomsatwar.tourney.join.desc", "Three knights, three rounds – each stronger than the last. Lose a joust and you are out.",
                "Drei Ritter, drei Runden – jeder stärker als der letzte. Wer eine Tjost verliert, scheidet aus.");
        text.add("gui.kingdomsatwar.tourney.leave", "Give up", "Aufgeben");
        text.add("gui.kingdomsatwar.tourney.ranking", "Ranking", "Rangliste");
        text.add("gui.kingdomsatwar.tourney.fame", "Fame", "Ruhm");
        text.add("gui.kingdomsatwar.tourney.row", "Fame %s · %s wins in %s jousts · %s tournaments won",
                "Ruhm %s · %s Siege in %s Tjosten · %s Turniersiege");
        text.add("gui.kingdomsatwar.tourney.daily", "One tournament a day", "Ein Turnier am Tag");
    }
}
