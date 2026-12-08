package io.github.sirschrolli.kingdomsatwar.datagen;

/** Übersetzungen der Gildenherolde und ihrer Aufträge (seit 2.0) – Englisch und Deutsch. */
final class QuestLang {
    private QuestLang() {}

    static void register(EconomyLang.Text t) {
        t.add("entity.kingdomsatwar.guild_herald", "Guild Herald", "Gildenherold");
        t.add("entity.kingdomsatwar.guild_herald.titled", "Guild Herald %s", "Gildenherold %s");
        t.add("entity.kingdomsatwar.guild_herald.titled_female", "Guild Herald %s", "Gildenheroldin %s");
        t.add("item.kingdomsatwar.guild_herald_spawn_egg", "Guild Herald Spawn Egg", "Gildenherold-Spawn-Ei");
        titles(t);
        targets(t);
        gui(t);
        t.add("quest.kingdomsatwar.completed", "Quest completed: %s", "Auftrag erfüllt: %s");
        t.add("quest.kingdomsatwar.hunted", "%s: done – return to a guild herald", "%s: geschafft – zurück zu einem Gildenherold");
        t.add("quest.kingdomsatwar.progress", "%s: %s / %s", "%s: %s / %s");
    }

    private static void titles(EconomyLang.Text t) {
        // Stufe 1
        title(t, "harvest", "Harvest for the Mill", "Ernte für die Mühle");
        title(t, "timber", "Palisade Timber", "Palisadenholz");
        title(t, "coal", "Coal for the Forge", "Kohle für die Esse");
        title(t, "bread", "Garrison Bread", "Brot für die Wache");
        title(t, "wool", "Weaver's Wool", "Wolle für die Weber");
        title(t, "leather", "Saddler's Leather", "Sattlerleder");
        title(t, "iron", "Armoury Iron", "Eisen für Waffen");
        title(t, "salt", "Salt for the Larder", "Salz für den Winter");
        title(t, "night_watch", "Night Watch", "Nachtwache");
        title(t, "rest_for_the_dead", "Rest for the Dead", "Ruhe für die Toten");
        // Stufe 2
        title(t, "treasury", "The Royal Treasury", "Der Kronschatz");
        title(t, "crown_jewels", "Crown Jewels", "Kronjuwelen");
        title(t, "master_smith", "The Master Smith", "Der Meisterschmied");
        title(t, "quartz", "Glazier's Quartz", "Quarz für Glaser");
        title(t, "alchemist", "Alchemist's Order", "Alchemistenbedarf");
        title(t, "observatory", "The Observatory", "Für die Sternwarte");
        title(t, "enderwood", "Enderwood", "Enderholz");
        title(t, "rose_quartz", "Rose Quartz", "Rosenquarz");
        title(t, "trial_by_fire", "Trial by Fire", "Feuerprobe");
        title(t, "shadow_hunt", "Shadow Hunt", "Schattenjagd");
        title(t, "fae_thorns", "Thorns of the Fae", "Dornen im Feenreich");
        title(t, "beyond_the_end", "Beyond the End", "Jenseits des Endes");
        // Stufe 3
        title(t, "sea_silver", "Sea Silver", "Seesilber");
        title(t, "aquamarine", "For the Queen", "Für die Königin");
        title(t, "dusk_quartz", "Dusk Quartz", "Dämmerquarz");
        title(t, "sky_iron", "Iron from the Sky", "Eisen vom Himmel");
        title(t, "chaos_iron", "Chaos Iron", "Chaoseisen");
        title(t, "clockmaker", "For the Clockmaker", "Für den Uhrmacher");
        title(t, "phasit", "For the Mages", "Für die Magier");
        title(t, "moonstone", "Moonstones", "Mondsteine");
        title(t, "void_wardens", "Wardens of the Void", "Wächter der Leere");
        title(t, "into_chaos", "Into Chaos", "Hinab ins Chaos");
        title(t, "deep_sea_hunt", "Hunt in the Deep", "Jagd in der Tiefe");
        title(t, "bounty", "Bounty", "Kopfgeld");
        // Gruppen (beliebige Stämme, beliebige Wolle)
        t.add("quest.kingdomsatwar.group.timber", "any logs", "beliebige Stämme");
        t.add("quest.kingdomsatwar.group.wool", "any wool", "beliebige Wolle");
    }

    private static void title(EconomyLang.Text t, String id, String en, String de) {
        t.add("quest.kingdomsatwar." + id, en, de);
    }

    private static void targets(EconomyLang.Text t) {
        target(t, "overworld", "monsters in the Overworld", "Monster in der Oberwelt");
        target(t, "undead", "undead", "Untote");
        target(t, "nether", "monsters in the Nether", "Monster im Nether");
        target(t, "end", "monsters in the End", "Monster im End");
        target(t, "shadow", "monsters in the Shadow World", "Monster in der Schattenwelt");
        target(t, "fae", "monsters in the Fae Realm", "Monster im Feenreich");
        target(t, "void", "monsters in the Void", "Monster in der Leere");
        target(t, "abyss", "monsters in the Abyss", "Monster im Abgrund");
        target(t, "urmeer", "monsters in the Primordial Sea", "Monster im Urmeer");
        target(t, "miniboss", "mini-boss", "Mini-Boss");
    }

    private static void target(EconomyLang.Text t, String id, String en, String de) {
        t.add("quest.kingdomsatwar.target." + id, en, de);
    }

    private static void gui(EconomyLang.Text t) {
        String p = "gui.kingdomsatwar.quests.";
        t.add(p + "title", "Quest Board", "Auftragstafel");
        t.add(p + "done", "Completed: %s", "Erfüllt: %s");
        t.add(p + "offers", "Offers", "Angebote");
        t.add(p + "fresh", "new in %s", "neue in %s");
        t.add(p + "active", "Your Quests (%s/%s)", "Deine Aufträge (%s/%s)");
        t.add(p + "no_offers", "No more offers today – come back tomorrow.", "Heute gibt es keine Angebote mehr – komm morgen wieder.");
        t.add(p + "none", "No quests yet – accept one on the left.", "Noch keine Aufträge – nimm links eines an.");
        t.add(p + "accept", "Accept", "Annehmen");
        t.add(p + "full", "You already have three quests.", "Du hast schon drei Aufträge.");
        t.add(p + "turn_in", "Turn in", "Abgeben");
        t.add(p + "not_ready", "Not finished yet", "Noch nicht erfüllt");
        t.add(p + "abandon", "Give up", "Aufgeben");
        t.add(p + "abandon_confirm", "Click again to give up", "Zum Aufgeben noch einmal klicken");
        t.add(p + "hunt", "Slay %s %s", "Erlege %s %s");
        t.add(p + "collect", "Bring %s × %s", "Bringe %s × %s");
        t.add(p + "count", "%s / %s", "%s / %s");
        t.add(p + "reward", "Reward", "Belohnung");
        t.add(p + "reward_xp", "%s hero experience", "%s Heldenerfahrung");
        t.add(p + "reward_reputation", "+%s fame", "+%s Ansehen");
        t.add(p + "reward_bonus", "and: %s", "dazu: %s");
        t.add(p + "tier", "Difficulty: %s of 3", "Schwierigkeit: %s von 3");
    }
}
