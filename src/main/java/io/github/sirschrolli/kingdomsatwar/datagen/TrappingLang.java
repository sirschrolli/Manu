package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Fallenstellers (3.7.6): Schlinge und Kastenfalle mit ihren Hinweisen, die Fuchsfelle und die Fellteppiche. */
final class TrappingLang {
    private TrappingLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.snare", "Snare", "Schlinge");
        text.add("lore.kingdomsatwar.snare.1", "Set it on earth, sand or snow where hares run – far from people and light",
                "Auf Erde, Sand oder Schnee stellen, wo Hasen laufen – fern von Menschen und Licht");
        text.add("lore.kingdomsatwar.snare.2", "Right-click to take the catch; now and then it tears",
                "Rechtsklick nimmt den Fang; hin und wieder reißt sie");
        text.add("block.kingdomsatwar.animal_trap", "Box Trap", "Kastenfalle");
        text.add("lore.kingdomsatwar.animal_trap.1", "Bait: carrots or dandelions for hares, berries for foxes",
                "Köder: Karotten oder Löwenzahn für Hasen, Beeren für Füchse");
        text.add("lore.kingdomsatwar.animal_trap.2", "Animals only come where it is quiet and dark – mostly at night",
                "Wild kommt nur, wo es ruhig und dunkel ist – meist nachts");
        text.add("lore.kingdomsatwar.animal_trap.3", "Right-click takes the catch; sneaking with an empty hand sets it free",
                "Rechtsklick nimmt den Fang; geduckt mit leerer Hand lässt du ihn frei");
        text.add("item.kingdomsatwar.fox_pelt", "Fox Pelt", "Fuchsfell");
        text.add("item.kingdomsatwar.silver_fox_pelt", "Silver Fox Pelt", "Silberfuchsfell");
        text.add("item.kingdomsatwar.arctic_fox_pelt", "Arctic Fox Pelt", "Polarfuchsfell");
        text.add("item.kingdomsatwar.desert_fox_pelt", "Desert Fox Pelt", "Wüstenfuchsfell");
        text.add("lore.kingdomsatwar.fox_pelt.1", "Thick red fur – the tanner pays for it", "Dichtes rotes Fell – der Gerber zahlt dafür");
        text.add("lore.kingdomsatwar.silver_fox_pelt.1", "Rare and precious – dark fur with silver tips",
                "Selten und kostbar – dunkles Fell mit silbernen Spitzen");
        text.add("lore.kingdomsatwar.arctic_fox_pelt.1", "Snow-white winter fur", "Schneeweißes Winterfell");
        text.add("lore.kingdomsatwar.desert_fox_pelt.1", "Short sand-coloured fur from the desert", "Kurzes sandfarbenes Fell aus der Wüste");
        text.add("block.kingdomsatwar.fox_rug", "Fox Fur Rug", "Fuchsfellteppich");
        text.add("block.kingdomsatwar.silver_fox_rug", "Silver Fox Fur Rug", "Silberfuchsfellteppich");
        text.add("block.kingdomsatwar.arctic_fox_rug", "Arctic Fox Fur Rug", "Polarfuchsfellteppich");
        text.add("block.kingdomsatwar.desert_fox_rug", "Desert Fox Fur Rug", "Wüstenfuchsfellteppich");
        text.add("message.kingdomsatwar.trapping.snare_torn", "The snare has torn", "Die Schlinge ist gerissen");
    }
}
