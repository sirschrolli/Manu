package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Herrscher, ihrer Truppen und der geplanten Kriege (seit 2.0). */
final class RulerLang {
    private RulerLang() {}

    static void register(WarLang.Text text) {
        // die Bossleisten der vier großen Herrscher
        text.add("boss.kingdomsatwar.ruler_harald", "King Harald the Grey", "König Harald der Graue");
        text.add("boss.kingdomsatwar.ruler_morwen", "Duchess Morwen of Rabenstein", "Herzogin Morwen von Rabenstein");
        text.add("boss.kingdomsatwar.ruler_kasimir", "Prince Kasimir of Dornfels", "Fürst Kasimir von Dornfels");
        text.add("boss.kingdomsatwar.ruler_ansgar", "Count Ansgar of Silberau", "Graf Ansgar von Silberau");
        text.add("kingdomsatwar.music.battle_royal_1", "Kingdoms at War – Crown and Blade", "Kingdoms at War – Krone und Klinge");
        text.add("kingdomsatwar.music.battle_royal_2", "Kingdoms at War – Crown and Blade (Broken Armor)", "Kingdoms at War – Krone und Klinge (Die Rüstung bricht)");
        text.add("entity.kingdomsatwar.war_raven", "War Raven", "Kriegsrabe");
        text.add("entity.kingdomsatwar.thrown_scythe", "Raven Scythe", "Rabensense");
    }
}
