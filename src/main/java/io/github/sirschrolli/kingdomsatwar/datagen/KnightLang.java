package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte von Ritter und Reiter (seit 2.5): die Wurfwaffen (2.5.0) und die Rossharnische (2.5.1). */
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
    }
}
