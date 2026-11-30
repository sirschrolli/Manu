package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte von Ritter und Reiter (seit 2.5): die Wurfwaffen (2.5.0), die Rossharnische (2.5.1) und der berittene Kampf (2.5.2). */
final class KnightLang {
    private KnightLang() {}

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.throwing_knife", "Throwing Knife", "Wurfmesser");
        text.add("item.kingdomsatwar.throwing_axe", "Throwing Axe", "Wurfbeil");
        text.add("item.kingdomsatwar.javelin", "Javelin", "Wurfspeer");
        text.add("item.kingdomsatwar.bola", "Bola", "Bola");
        text.add("entity.kingdomsatwar.thrown_weapon", "Thrown Weapon", "Wurfwaffe");
        text.add("lore.kingdomsatwar.throwing_knife.1", "Fast and straight – throw, and throw again", "Schnell und gerade – werfen, gleich noch einmal");
        text.add("lore.kingdomsatwar.throwing_axe.1", "Heavy and spinning – hits hard and knocks back",
                "Schwer und sich überschlagend – trifft hart und wirft zurück");
        text.add("lore.kingdomsatwar.throwing_axe.2", "Pick it up again where it lands", "Wo es liegt, hebt man es wieder auf");
        text.add("lore.kingdomsatwar.javelin.1", "Hold to draw back, release to throw", "Gedrückt halten zum Ausholen, loslassen zum Werfen");
        text.add("lore.kingdomsatwar.javelin.2", "The longer you draw back, the farther and harder", "Je länger ausgeholt, desto weiter und härter");
        text.add("lore.kingdomsatwar.bola.1", "Wraps itself around the legs", "Wickelt sich um die Beine");
        text.add("lore.kingdomsatwar.bola.2", "Whoever is hit barely moves for a few seconds", "Wer getroffen ist, kommt ein paar Sekunden kaum vom Fleck");
        // die Rossharnische (2.5.1)
        text.add("item.kingdomsatwar.chain_barding", "Chain Barding", "Kettenharnisch");
        text.add("item.kingdomsatwar.steel_barding", "Steel Barding", "Stahlharnisch");
        text.add("item.kingdomsatwar.mithril_barding", "Mithril Barding", "Mithrilharnisch");
        text.add("lore.kingdomsatwar.chain_barding.1", "Chain mail over neck and body, a leather chanfron",
                "Kettengeflecht über Hals und Rumpf, eine lederne Stirnplatte");
        text.add("lore.kingdomsatwar.steel_barding.1", "Plates with brass rivets, from the brow to the croup",
                "Platten mit Messingnieten, von der Stirn bis zur Kruppe");
        text.add("lore.kingdomsatwar.mithril_barding.1", "Bright and light, with golden tendrils", "Hell und leicht, mit goldenen Ranken");
        for (String barding : new String[] {"chain_barding", "steel_barding", "mithril_barding"}) {
            text.add("lore.kingdomsatwar." + barding + ".2", "Dyed, the horse wears a caparison over it (wash it off in a cauldron)",
                    "Gefärbt trägt das Ross eine Schabracke darüber (im Kessel abwaschen)");
        }
        // der berittene Kampf (2.5.2)
        text.add("item.kingdomsatwar.knight_lance", "Knight's Lance", "Ritterlanze");
        text.add("lore.kingdomsatwar.knight_lance.1", "Hold to lower it – at a gallop it strikes with the force of the horse",
                "Gedrückt halten zum Einlegen – im Galopp trifft sie mit der Wucht des Rosses");
        text.add("lore.kingdomsatwar.knight_lance.2", "Lifts riders out of the saddle", "Hebt Reiter aus dem Sattel");
        text.add("lore.kingdomsatwar.knight_lance.3", "Dyed, it carries a pennant (wash it off in a cauldron)",
                "Gefärbt trägt sie einen Wimpel (im Kessel abwaschen)");
        text.add("item.kingdomsatwar.quintain", "Quintain", "Stechpuppe");
        text.add("entity.kingdomsatwar.quintain", "Quintain", "Stechpuppe");
        text.add("lore.kingdomsatwar.quintain.1", "A target for the lance: strike the shield at a gallop",
                "Übungsziel für die Lanze: den Schild im Galopp treffen");
        text.add("lore.kingdomsatwar.quintain.2", "Too slow, and the sandbag catches you", "Wer zu langsam ist, den holt der Sandsack ein");
        text.add("quintain.kingdomsatwar.weak", "Too slow – mind the sandbag!", "Zu langsam – Vorsicht, der Sandsack!");
        text.add("quintain.kingdomsatwar.hit", "Hit! Force %s", "Treffer! Wucht %s");
        text.add("quintain.kingdomsatwar.good", "Good thrust! Force %s", "Guter Stoß! Wucht %s");
        text.add("quintain.kingdomsatwar.master", "Master thrust! Force %s", "Meisterstoß! Wucht %s");
        text.add("quintain.kingdomsatwar.sandbag", "The sandbag got you!", "Der Sandsack hat dich erwischt!");
    }
}
