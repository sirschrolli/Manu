package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Wünschen der 1.1: das Leere verzauberte Buch und das Fassschloss mit seinem PIN-Fenster. */
final class LockLang {
    private LockLang() {}

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.blank_enchanted_book", "Blank Enchanted Book", "Leeres verzaubertes Buch");
        text.add("item.kingdomsatwar.blank_enchanted_book.only_mending", "Only a book with nothing but Mending can be copied",
                "Abschreiben lässt sich nur ein Buch, auf dem nichts als Reparatur steht");
        text.add("lore.kingdomsatwar.blank_enchanted_book.1", "Holds no enchantment yet", "Trägt noch keine Verzauberung");
        text.add("lore.kingdomsatwar.blank_enchanted_book.2", "Copy Mending onto it: the Mending book above, bottles o' enchanting all around",
                "Reparatur abschreiben: das Reparatur-Buch darüber, ringsum Erfahrungsfläschchen");

        text.add("item.kingdomsatwar.barrel_lock", "Barrel Lock", "Fassschloss");
        text.add("lore.kingdomsatwar.barrel_lock.1", "Right-click a barrel and choose four digits", "Rechtsklick auf ein Fass, dann vier Ziffern wählen");
        text.add("lore.kingdomsatwar.barrel_lock.2", "Only you can break the locked barrel", "Nur du kannst das verschlossene Fass abbauen");
        text.add("lock.kingdomsatwar.locked", "The barrel is locked.", "Das Fass ist verschlossen.");
        text.add("lock.kingdomsatwar.removed", "You take the lock off.", "Du nimmst das Schloss ab.");
        text.add("lock.kingdomsatwar.not_yours", "Locked – only whoever locked it can break it", "Verschlossen – abbauen kann es nur, wer es verschlossen hat");

        text.add("gui.kingdomsatwar.lock.title", "Barrel Lock", "Fassschloss");
        text.add("gui.kingdomsatwar.lock.choose", "Choose four digits", "Wähle vier Ziffern");
        text.add("gui.kingdomsatwar.lock.enter", "Enter the PIN", "Gib die PIN ein");
        text.add("gui.kingdomsatwar.lock.right", "It clicks open.", "Es springt auf.");
        text.add("gui.kingdomsatwar.lock.wrong", "Wrong – tries left: %s", "Falsch – noch %s Versuche");
        text.add("gui.kingdomsatwar.lock.wrong.last", "Wrong – one try left", "Falsch – noch ein Versuch");
        text.add("gui.kingdomsatwar.lock.wait", "Too many mistakes – wait %s s", "Zu oft falsch – warte %s s");
        text.add("gui.kingdomsatwar.lock.confirm", "Press ✔ to lock it", "Mit ✔ verschließen");
        text.add("gui.kingdomsatwar.lock.open", "Open", "Öffnen");
        text.add("gui.kingdomsatwar.lock.remove", "Take the lock off", "Schloss abnehmen");
    }
}
