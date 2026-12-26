package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Glasbläserei (3.2.14): Buntglasfenster in zwölf Mustern, Glasbläsertisch, Glasmacherpfeife. */
final class GlassworksLang {
    private GlassworksLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.stained_window", "Stained Glass Window", "Buntglasfenster");
        pattern(text, "rose", "Rose", "Rosette", "Rose Window", "Rosettenfenster");
        pattern(text, "lily", "Lily", "Lilie", "Lily Window", "Lilienfenster");
        pattern(text, "cross", "Cross", "Kreuz", "Cross Window", "Kreuzfenster");
        pattern(text, "shield", "Coat of Arms", "Wappen", "Coat of Arms Window", "Wappenfenster");
        pattern(text, "star", "Star", "Stern", "Star Window", "Sternfenster");
        pattern(text, "sun", "Sun", "Sonne", "Sun Window", "Sonnenfenster");
        pattern(text, "moon", "Moon", "Mond", "Moon Window", "Mondfenster");
        pattern(text, "crown", "Crown", "Krone", "Crown Window", "Kronenfenster");
        pattern(text, "dragon", "Dragon", "Drache", "Dragon Window", "Drachenfenster");
        pattern(text, "sword", "Sword", "Schwert", "Sword Window", "Schwertfenster");
        pattern(text, "lozenge", "Lozenges", "Rauten", "Lozenge Window", "Rautenfenster");
        pattern(text, "frame", "Border", "Rahmen", "Bordered Window", "Rahmenfenster");
        text.add("item.kingdomsatwar.stained_window.colors", "Ground: %s · Figure: %s", "Grund: %s · Motiv: %s");

        text.add("block.kingdomsatwar.glass_bench", "Glassblower's Bench", "Glasbläsertisch");
        text.add("lore.kingdomsatwar.glass_bench.1", "Glass panes and two dyes: stained glass windows", "Glasscheiben und zwei Farbstoffe: Buntglasfenster");
        text.add("lore.kingdomsatwar.glass_bench.2", "Twelve patterns – up to four windows at once", "Zwölf Muster – bis zu vier Fenster auf einmal");
        text.add("container.kingdomsatwar.glass_bench", "Glassblower's Bench", "Glasbläsertisch");
        text.add("gui.kingdomsatwar.glass_bench.choose", "Click: blow this pattern", "Klicken: dieses Muster blasen");
        text.add("gui.kingdomsatwar.glass_bench.glass", "Glass panes (plain or leaded)", "Glasscheiben (schlicht oder Bleiglas)");
        text.add("gui.kingdomsatwar.glass_bench.ground", "Dye for the ground glass", "Farbstoff für das Grundglas");
        text.add("gui.kingdomsatwar.glass_bench.figure", "Dye for the figure", "Farbstoff für das Motiv");

        text.add("item.kingdomsatwar.glass_pipe", "Glassblowing Pipe", "Glasmacherpfeife");
        text.add("lore.kingdomsatwar.glass_pipe.1", "The glassblower's tool – part of his bench", "Das Werkzeug des Glasbläsers – Teil seines Tischs");
    }

    private static void pattern(HeroLang.Text text, String id, String en, String de, String windowEn, String windowDe) {
        text.add("window_pattern.kingdomsatwar." + id, en, de);
        text.add("block.kingdomsatwar.stained_window." + id, windowEn, windowDe);
    }
}
