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
        // die Leisten der Herrscher kleinerer Reiche: ihr Name mit Titel und Beinamen
        text.add("boss.kingdomsatwar.ruler_barony.named", "%s", "%s");
        text.add("boss.kingdomsatwar.ruler_county.named", "%s", "%s");
        text.add("boss.kingdomsatwar.ruler_march.named", "%s", "%s");
        text.add("boss.kingdomsatwar.ruler_principality.named", "%s", "%s");
        text.add("boss.kingdomsatwar.ruler_duchy.named", "%s", "%s");
        text.add("boss.kingdomsatwar.ruler_kingdom.named", "%s", "%s");
        // was der Erzähler zu ihnen sagt
        text.add("story.kingdomsatwar.narration.boss_ruler_harald", "King Harald the Grey. His shield has outlived four wars. And all four opponents.",
                "König Harald der Graue. Sein Schild hat vier Kriege überstanden. Und alle vier Gegner.");
        text.add("story.kingdomsatwar.narration.boss_ruler_morwen", "Duchess Morwen. Her ravens have been circling you for quite a while.",
                "Herzogin Morwen. Ihre Raben kreisen schon eine ganze Weile über dir.");
        text.add("story.kingdomsatwar.narration.boss_ruler_kasimir", "Prince Kasimir. He looks splendid when he wins. No one has ever seen him look otherwise.",
                "Fürst Kasimir. Er sieht prächtig aus, wenn er gewinnt. Anders kennt ihn niemand.");
        text.add("story.kingdomsatwar.narration.boss_ruler_ansgar", "Count Ansgar. He salutes every opponent. Few get to return it.",
                "Graf Ansgar. Er grüßt jeden Gegner. Zum Zurückgrüßen kommen die wenigsten.");
        text.add("story.kingdomsatwar.narration.boss_ruler_barony", "A small castle, a great name. Both will be defended to the last.",
                "Eine kleine Burg, ein großer Name. Beides wird bis zuletzt verteidigt.");
        text.add("story.kingdomsatwar.narration.boss_ruler_county", "A title can be inherited. A sword arm cannot.",
                "Den Titel kann man erben. Den Schwertarm nicht.");
        text.add("story.kingdomsatwar.narration.boss_ruler_march", "Whoever holds a border march sleeps in armour.",
                "Wer eine Grenzmark hält, schläft in der Rüstung.");
        text.add("story.kingdomsatwar.narration.boss_ruler_principality", "Princes rarely fight in person. Today there will be an exception.",
                "Fürsten kämpfen selten selbst. Heute gibt es eine Ausnahme.");
        text.add("story.kingdomsatwar.narration.boss_ruler_duchy", "A duchy does not fall in a day. Try it anyway.",
                "Ein Herzogtum fällt nicht an einem Tag. Versuch es trotzdem.");
        text.add("story.kingdomsatwar.narration.boss_ruler_kingdom", "A crown is not worn as jewellery. You are about to find out.",
                "Eine Krone trägt man nicht zum Schmuck. Das wirst du gleich merken.");
        text.add("entity.kingdomsatwar.war_raven", "War Raven", "Kriegsrabe");
        text.add("entity.kingdomsatwar.thrown_scythe", "Raven Scythe", "Rabensense");
    }
}
