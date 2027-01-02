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
        // besiegt: Er kniet, und der Sieger spricht das Urteil
        text.add("dynasty.kingdomsatwar.kneels.title", "Victory", "Sieg");
        text.add("dynasty.kingdomsatwar.kneels", "%s kneels before you", "%s kniet vor dir");
        text.add("dynasty.kingdomsatwar.kneels.hint", "%s has surrendered. Weapons are lowered – speak to them and pass your judgement.",
                "%s hat sich ergeben. Die Waffen ruhen – sprich dein Urteil (Rechtsklick).");
        text.add("dynasty.kingdomsatwar.not_yours", "Only the victor may judge %s.", "Über %s richtet nur der Sieger.");
        text.add("dynasty.kingdomsatwar.verdict.pardon", "%1$s is pardoned, keeps the crown of %2$s and swears to pay tribute to %3$s.",
                "%1$s ist begnadigt, behält die Krone (%2$s) und schwört, %3$s Tribut zu zahlen.");
        text.add("dynasty.kingdomsatwar.verdict.pardon.conquered", "%1$s is pardoned and leaves the country. The feud over %2$s is settled.",
                "%1$s ist begnadigt und verlässt das Land. Der Streit um den Thron (%2$s) ist begraben.");
        text.add("dynasty.kingdomsatwar.verdict.depose", "%1$s is deposed. The throne is empty (%2$s) – seize the banner behind it, and the castle is yours.",
                "%1$s ist abgesetzt. Der Thron ist leer (%2$s) – greif nach dem Banner dahinter, und die Burg ist dein.");
        text.add("dynasty.kingdomsatwar.verdict.capture", "%1$s is your captive. Lead them on the chain to the jail of a settlement; their house will pay (%2$s).",
                "%1$s ist gefangen. Führ den hohen Gast an der Kette in den Kerker einer Siedlung; sein Haus wird zahlen (%2$s).");
        text.add("dynasty.kingdomsatwar.escaped", "%s has escaped – and will be back.", "%s ist entkommen – und kommt wieder.");
        text.add("dynasty.kingdomsatwar.ransomed", "%1$s is free. Their house pays %2$s.", "%1$s ist frei. Das Haus zahlt %2$s.");
        text.add("dynasty.kingdomsatwar.handed_over", "%1$s faces the judge. You receive %2$s – and make an enemy of the whole family.",
                "%1$s steht vor dem Richter. Du bekommst %2$s – und die ganze Familie zum Feind.");
        text.add("dynasty.kingdomsatwar.return.title", "The Return", "Die Rückkehr");
        text.add("dynasty.kingdomsatwar.return.subtitle", "%s has come back for revenge", "%s ist zurück und will Rache");
        text.add("dynasty.kingdomsatwar.return", "%1$s has gathered new strength and wears the crown again (%2$s). The next army comes with its ruler at the head.",
                "%1$s hat neue Kräfte gesammelt und trägt wieder die Krone (%2$s). Das nächste Heer führt der Herrscher selbst an.");
        text.add("dynasty.kingdomsatwar.heir.title", "The Heir", "Der Erbe");
        text.add("dynasty.kingdomsatwar.heir.subtitle", "%s takes the crown and swears revenge", "%s greift nach der Krone und schwört Rache");
        text.add("dynasty.kingdomsatwar.heir", "%1$s has claimed the crown (%2$s) and will avenge the family. The next army comes with its ruler at the head.",
                "%1$s hat die Krone geerbt (%2$s) und will die Familie rächen. Das nächste Heer führt der neue Herrscher selbst an.");
        text.add("dynasty.kingdomsatwar.oath.title", "The Broken Oath", "Der gebrochene Schwur");
        text.add("dynasty.kingdomsatwar.oath.subtitle", "%s betrays you", "%s verrät dich");
        text.add("dynasty.kingdomsatwar.oath", "%1$s breaks the oath, pays no more tribute and declares war (%2$s).",
                "%1$s bricht den Schwur, zahlt keinen Tribut mehr und erklärt dir den Krieg (%2$s).");
        text.add("gui.kingdomsatwar.verdict.title", "Your Judgement", "Dein Urteil");
        text.add("gui.kingdomsatwar.verdict.pardon", "Pardon", "Begnadigen");
        text.add("gui.kingdomsatwar.verdict.pardon.desc", "Keeps the throne, makes peace and pays %s a day. Some rulers keep their word.",
                "Behält den Thron, schließt Frieden und zahlt dir %s am Tag. Manche halten ihr Wort.");
        text.add("gui.kingdomsatwar.verdict.pardon.conquered", "Leaves the country for good. You keep the castle and gain renown.",
                "Verlässt das Land für immer. Du behältst die Burg und gewinnst Ansehen.");
        text.add("gui.kingdomsatwar.verdict.depose", "Depose", "Absetzen");
        text.add("gui.kingdomsatwar.verdict.depose.desc", "The throne is empty, the castle can be taken. But exiles gather armies, and heirs have long memories.",
                "Der Thron ist leer, die Burg lässt sich erobern. Doch Verjagte sammeln Heere, und Erben vergessen nichts.");
        text.add("gui.kingdomsatwar.verdict.depose.conquered", "Chased away once more. That never settles it for long.",
                "Noch einmal davongejagt. Für lange hilft das nie.");
        text.add("gui.kingdomsatwar.verdict.capture", "Take captive", "Gefangen nehmen");
        text.add("gui.kingdomsatwar.verdict.capture.desc", "Follows you on the chain. In a settlement's jail, the realm offers %s after a day.",
                "Folgt dir an der Kette. Im Kerker einer Siedlung bietet das Reich nach einem Tag %s.");
        text.add("jail.kingdomsatwar.jailed.lord", "%s now sits in the jail. A realm without its ruler sends no armies.",
                "%s sitzt jetzt im Kerker. Ein Reich ohne Herrscher schickt keine Heere.");
        text.add("gui.kingdomsatwar.jail.lord", "RULER", "HERRSCHER");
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
