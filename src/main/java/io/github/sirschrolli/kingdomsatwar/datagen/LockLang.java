package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Wünschen der 1.1: das Leere verzauberte Buch. */
final class LockLang {
    private LockLang() {}

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.blank_enchanted_book", "Blank Enchanted Book", "Leeres verzaubertes Buch");
        text.add("lore.kingdomsatwar.blank_enchanted_book.1", "Holds no enchantment yet", "Trägt noch keine Verzauberung");
        text.add("lore.kingdomsatwar.blank_enchanted_book.2", "Copy Mending onto it: the Mending book above, bottles o' enchanting all around",
                "Reparatur abschreiben: das Reparatur-Buch darüber, ringsum Erfahrungsfläschchen");
    }
}
