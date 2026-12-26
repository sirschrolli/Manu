package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte zu Manuel dem Dungeon Master (3.2.8): sein Name, seine Sprüche vor dem Schlund und im Kampf, sein Spieltisch (das Fenster mit den
 * Stufen), die Titel beim Hineingehen und sein Würfel.
 */
final class DungeonMasterLang {
    private DungeonMasterLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.dungeon_master", "Manuel the Dungeon Master", "Manuel der Dungeon Master");
        text.add("entity.kingdomsatwar.master_die", "Manuel's Die", "Manuels Würfel");
        text.add("boss.kingdomsatwar.dungeon_master", "Manuel the Dungeon Master", "Manuel der Dungeon Master");

        // was er sagt
        String m = "message.kingdomsatwar.dungeon_master.";
        text.add(m + "says", "%s: \"%s\"", "%s: „%s“");
        text.add(m + "chosen.0", "As the dice fall. Have fun down there!", "Wie die Würfel fallen. Viel Spaß da unten!");
        text.add(m + "chosen.1", "One more curse – or a blessing? We shall see.", "Ein Fluch mehr – oder ein Segen? Wir werden sehen.");
        text.add(m + "chosen.2", "Tougher foes, more curses. Now it gets interesting!", "Härtere Gegner, mehr Flüche. Jetzt wird es spannend!");
        text.add(m + "chosen.3", "My very own campaign? Hehehe… See you at the end!", "Meine ganz eigene Kampagne? Hehehe … Wir sehen uns am Ende!");
        text.add(m + "too_late", "Too late – someone has already gone in. The dice have been cast.",
                "Zu spät – jemand ist schon hineingegangen. Die Würfel sind gefallen.");
        text.add(m + "waiting", "A dirty chuckle echoes from the guardian's hall… Manuel the Dungeon Master is waiting for you.",
                "Aus der Halle des Wächters hallt ein dreckiges Kichern … Manuel der Dungeon Master erwartet euch.");
        text.add(m + "challenge", "Roll for initiative!", "Würfelt Initiative!");
        text.add(m + "no_creative", "Manuel doesn't play with cheaters.", "Manuel spielt nicht mit Schummlern.");
        text.add(m + "phase2", "Let's see how you handle THIS encounter!", "Mal sehen, wie ihr mit DIESER Begegnung fertig werdet!");
        text.add(m + "phase3", "No more fudging the dice – from now on I roll in the open!",
                "Schluss mit Schummeln hinter dem Schirm – ab jetzt würfle ich offen!");
        text.add(m + "nat20", "A natural twenty! Hehehe…", "Eine Natürliche Zwanzig! Hehehe …");
        text.add(m + "fumble", "A one?! … Nobody saw that.", "Eine Eins?! … Das hat niemand gesehen.");
        text.add(m + "crit", "Critical hit!", "Kritischer Treffer!");
        text.add(m + "curse", "Manuel rolls a curse: %s", "Manuel würfelt einen Fluch: %s");
        text.add(m + "reset", "Nobody left at the table? Then this session is over – I'll wait.",
                "Keiner mehr am Tisch? Dann ist die Runde vorbei – ich warte.");
        text.add(m + "defeated", "Well played… very well played. Take my die – you've earned it.",
                "Gut gespielt … sehr gut gespielt. Nehmt meinen Würfel – ihr habt ihn euch verdient.");

        // unter dem Namen des Dungeons beim Hineingehen
        text.add("title.kingdomsatwar.dungeon.mastery.1", "Manuel's Stage I – One More Curse", "Manuels Stufe I – Ein Fluch mehr");
        text.add("title.kingdomsatwar.dungeon.mastery.2", "Manuel's Stage II – Tougher Foes", "Manuels Stufe II – Harte Brocken");
        text.add("title.kingdomsatwar.dungeon.mastery.3", "Manuel's Campaign – he is waiting at the end", "Manuels Kampagne – er wartet am Ende");

        // sein Spieltisch
        String s = "screen.kingdomsatwar.dungeon_master.";
        text.add(s + "title", "Manuel's Game Table", "Manuels Spieltisch");
        text.add(s + "greeting", "“Well, adventurers? How hard would you like it?”", "„Na, Abenteurer? Wie schwer darf’s denn sein?“");
        text.add(s + "beyond", "Beyond the maw: %s", "Hinter dem Schlund: %s");
        text.add(s + "stage", "Stage %s", "Stufe %s");
        text.add(s + "stage.0", "As Rolled", "Wie gewürfelt");
        text.add(s + "stage.1", "One More Curse", "Ein Fluch mehr");
        text.add(s + "stage.2", "Tougher Foes", "Harte Brocken");
        text.add(s + "stage.3", "Manuel's Campaign", "Manuels Kampagne");
        text.add(s + "effect.none", "No extra curses", "Keine Extra-Flüche");
        text.add(s + "reward.none", "Normal loot and experience", "Gewöhnliche Beute und Erfahrung");
        // (seit 1.0 Beta 6 kürzer: auf der höchsten Stufe steht jetzt mehr auf der Karte)
        text.add(s + "effect.bane_one", "+%s curse/boon", "+%s Fluch/Segen");
        text.add(s + "effect.bane_many", "+%s curses/boons", "+%s Flüche/Segen");
        text.add(s + "effect.health", "Foes: ×%s health", "Gegner: ×%s Leben");
        text.add(s + "effect.health_damage", "Foes: ×%s health, +%s%% damage", "Gegner: ×%s Leben, +%s %% Schaden");
        text.add(s + "effect.manuel", "Manuel awaits you at the end!", "Manuel wartet am Ende!");
        text.add(s + "reward.xp", "+%s%% experience", "+%s %% Erfahrung");
        text.add(s + "reward.loot", "+%s%% loot", "+%s %% Beute");
        text.add(s + "reward.die", "Manuel's Die", "Manuels Würfel");
        text.add(s + "chosen", "Chosen", "Gewählt");
        text.add(s + "hint", "Your choice applies to the dungeon behind this maw – until someone enters it.",
                "Die Wahl gilt für den Dungeon hinter diesem Schlund – bis ihn jemand betritt.");
        text.add(s + "hint_max", "Stage 3: Manuel vanishes and awaits you at the end of the dungeon. There is no way back!",
                "Stufe 3: Manuel verschwindet und erwartet euch am Ende des Dungeons. Ein Zurück gibt es nicht!");
        text.add(s + "confirm", "Click again – then there's no way back!", "Noch einmal klicken – dann gibt es kein Zurück!");

        // sein Würfel
        text.add("item.kingdomsatwar.master_die", "Manuel's Die", "Manuels Würfel");
        text.add("lore.kingdomsatwar.master_die.1", "Only Manuel drops it – at the hardest stage", "Nur Manuel lässt ihn fallen – auf der höchsten Stufe");
        text.add("lore.kingdomsatwar.master_die.2", "Roll it: a 1 is a fumble, 2–19 a blessing", "Wirf ihn: Eine 1 ist ein Patzer, 2–19 ein Segen");
        text.add("lore.kingdomsatwar.master_die.3", "A natural 20 makes you mighty (then 5 minutes rest)",
                "Eine 20 macht dich stark (danach 5 Minuten Pause)");
        text.add("message.kingdomsatwar.master_die.roll", "You roll a %s – %s", "Du würfelst eine %s – %s");
        text.add("message.kingdomsatwar.master_die.fumble", "Fumble!", "Patzer!");
        text.add("message.kingdomsatwar.master_die.crit", "Critical!", "Kritisch!");
    }
}
