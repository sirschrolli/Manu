package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte von Kerker und Lösegeld (3.2.4): Fesseln, Pult des Kerkermeisters, Pritsche, Ergeben, das Kerkerbuch. */
final class JailLang {
    private JailLang() {}

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.shackles", "Shackles", "Fesseln");
        text.add("lore.kingdomsatwar.shackles.1", "Bind a bandit who has surrendered", "Fesselt einen Banditen, der sich ergeben hat");
        text.add("lore.kingdomsatwar.shackles.2", "Then lead him on the chain to a jail", "Dann führst du ihn an der Kette in einen Kerker");
        text.add("block.kingdomsatwar.jail_ledger", "Jailer's Desk", "Pult des Kerkermeisters");
        text.add("lore.kingdomsatwar.jail_ledger.1", "Hand in the bandits you lead in chains", "Hier gibst du ab, wen du an der Kette führst");
        text.add("lore.kingdomsatwar.jail_ledger.2", "They sit on the bunks nearby", "Sie sitzen auf den Pritschen in der Nähe ein");
        text.add("block.kingdomsatwar.prison_bunk", "Prison Bunk", "Pritsche");
        text.add("lore.kingdomsatwar.prison_bunk.1", "A plank bed with straw", "Ein Brettergestell mit Stroh");
        text.add("lore.kingdomsatwar.prison_bunk.2", "Place it in a cell near a jailer's desk", "In eine Zelle beim Pult des Kerkermeisters stellen");

        // sich ergeben, gefesselt, im Kerker
        text.add("bounty.kingdomsatwar.surrender", "%s surrenders – put him in shackles!", "%s ergibt sich – leg ihm Fesseln an!");
        text.add("bounty.kingdomsatwar.bound", "%s is in chains. Take him to the jail of a settlement.",
                "%s ist gefesselt. Bring ihn in den Kerker einer Siedlung.");
        text.add("bounty.kingdomsatwar.slain_captive", "You slew %s, who had surrendered – that costs you reputation.",
                "Du hast %s erschlagen, der sich ergeben hatte – das kostet dich Ansehen.");
        text.add("bounty.kingdomsatwar.shout.surrender.0", "Mercy! I yield!", "Gnade! Ich ergebe mich!");
        text.add("bounty.kingdomsatwar.shout.surrender.1", "Enough – I lay down my sword.", "Genug – ich strecke die Waffen.");
        text.add("bounty.kingdomsatwar.shout.surrender.2", "Spare me, and my gang will pay!", "Verschont mich – meine Bande zahlt!");
        text.add("jail.kingdomsatwar.jailed", "%s now sits in the jail.", "%s sitzt jetzt im Kerker.");
        text.add("jail.kingdomsatwar.full", "There is no free bunk in this jail.", "In diesem Kerker ist keine Pritsche mehr frei.");
        text.add("jail.kingdomsatwar.ransomed", "The gang of %s pays %s ransom – he is free.", "Die Bande von %s zahlt %s Lösegeld – er ist frei.");
        text.add("jail.kingdomsatwar.handed_over", "%s is handed over to the judge: %s.", "%s wird dem Richter übergeben: %s.");

        // der Steckbrief
        text.add("gui.kingdomsatwar.wanted.stamp.captured", "CAPTURED", "GEFANGEN");
        text.add("gui.kingdomsatwar.wanted.stamp.captured.hint", "Hand him over at a jail", "Im Kerker ausliefern");
        text.add("gui.kingdomsatwar.wanted.state.captured", "The captain is captured – hand him over at a jail",
                "Der Hauptmann ist gefangen – im Kerker ausliefern");
        text.add("gui.kingdomsatwar.map_table.camp.captured", "Captain captured", "Hauptmann gefangen");

        // das Kerkerbuch
        text.add("gui.kingdomsatwar.jail.title", "Jail Ledger", "Kerkerbuch");
        text.add("gui.kingdomsatwar.jail.subtitle", "Who sits here", "Wer hier einsitzt");
        text.add("gui.kingdomsatwar.jail.empty", "Nobody sits here.", "Niemand sitzt ein.");
        text.add("gui.kingdomsatwar.jail.empty.hint",
                "Bandits sometimes surrender when badly wounded. Bind them with shackles, lead them here on the chain and click the desk.",
                "Schwer verwundet ergibt sich mancher Bandit. Leg ihm Fesseln an, führ ihn an der Kette hierher und klick auf das Pult.");
        text.add("gui.kingdomsatwar.jail.today", "since today", "seit heute");
        text.add("gui.kingdomsatwar.jail.day", "for a day", "seit einem Tag");
        text.add("gui.kingdomsatwar.jail.days", "for %s days", "seit %s Tagen");
        text.add("gui.kingdomsatwar.jail.no_offer", "no offer yet", "noch kein Angebot");
        text.add("gui.kingdomsatwar.jail.ransom", "Ransom", "Lösegeld");
        text.add("gui.kingdomsatwar.jail.ransom.hint", "Take the gang's money and let him go (no reputation)",
                "Das Geld der Bande nehmen und ihn laufen lassen (kein Ansehen)");
        text.add("gui.kingdomsatwar.jail.ransom.wait", "His gang makes an offer after a day in jail",
                "Seine Bande bietet nach einem Tag im Kerker");
        text.add("gui.kingdomsatwar.jail.hand_over", "Hand over", "Ausliefern");
        text.add("gui.kingdomsatwar.jail.hand_over.hint", "Hand him over to the judge for the bounty – and reputation",
                "Dem Richter übergeben: das Kopfgeld – und Ansehen");
        text.add("gui.kingdomsatwar.jail.captain", "CAPTAIN", "HAUPTMANN");
        // die Kerkerordnung auf der rechten Seite, solange sie frei ist
        text.add("gui.kingdomsatwar.jail.rules", "Jail Rules", "Kerkerordnung");
        text.add("gui.kingdomsatwar.jail.rules.ransom.title", "Ransom", "Lösegeld");
        text.add("gui.kingdomsatwar.jail.rules.ransom",
                "After a day in jail his gang offers money for him. If you take it, he goes free – and nobody thanks you for it.",
                "Nach einem Tag im Kerker bietet seine Bande Geld für ihn. Nimmst du es, ist er frei – Dank dafür gibt es keinen.");
        text.add("gui.kingdomsatwar.jail.rules.hand_over.title", "Hand over", "Ausliefern");
        text.add("gui.kingdomsatwar.jail.rules.hand_over", "The judge pays the bounty at once, and your reputation grows.",
                "Der Richter zahlt sofort das Kopfgeld, und dein Ansehen wächst.");
        text.add("gui.kingdomsatwar.jail.rules.captain.title", "The wanted captain", "Der gesuchte Hauptmann");
        text.add("gui.kingdomsatwar.jail.rules.captain",
                "His gang offers half again his bounty – but taken, the bounty is lost and the poster torn.",
                "Für ihn bietet die Bande anderthalbmal sein Kopfgeld – nimmst du es, verfällt das Kopfgeld samt Steckbrief.");
    }
}
