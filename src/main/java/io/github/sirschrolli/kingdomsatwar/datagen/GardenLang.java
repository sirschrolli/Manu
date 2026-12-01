package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Gärten und Statuen (3.2.1): Sockel, Statuen, Rosenbogen, Formschnitt und die zweite Seite im Reiter „Bauen“. */
final class GardenLang {
    private GardenLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.statue_pedestal", "Statue Pedestal", "Statuensockel");
        text.add("lore.kingdomsatwar.statue_pedestal.1", "A statue belongs on top", "Darauf gehört eine Statue");
        text.add("block.kingdomsatwar.knight_statue", "Knight Statue", "Ritterstatue");
        text.add("block.kingdomsatwar.king_statue", "King Statue", "Königsstatue");
        text.add("block.kingdomsatwar.dragon_statue", "Dragon Statue", "Drachenstatue");
        text.add("block.kingdomsatwar.lion_statue", "Lion Statue", "Löwenstatue");
        text.add("lore.kingdomsatwar.statue.1", "Carved from white calcite – finest on a pedestal",
                "Aus weißem Kalzit gehauen – am schönsten auf einem Sockel");
        text.add("block.kingdomsatwar.rose_arch", "Rose Arch", "Rosenbogen");
        text.add("lore.kingdomsatwar.rose_arch.1", "Three blocks high – you walk through between the posts",
                "Drei Blöcke hoch – man geht zwischen den Pfosten hindurch");
        text.add("lore.kingdomsatwar.rose_arch.2", "Side by side they become an arbour", "Nebeneinander werden sie zum Laubengang");
        text.add("block.kingdomsatwar.topiary_ball", "Topiary Ball", "Formschnittkugel");
        text.add("block.kingdomsatwar.topiary_cone", "Topiary Cone", "Formschnittkegel");
        text.add("block.kingdomsatwar.topiary_tiers", "Tiered Topiary", "Etagenformschnitt");
        text.add("lore.kingdomsatwar.topiary.1", "Box, clipped into shape in a clay pot", "Buchs im Tontopf, kunstvoll geschnitten");

        text.add("gui.kingdomsatwar.town.build.page.settlement", "Settlement", "Siedlung");
        text.add("gui.kingdomsatwar.town.build.page.castle", "Castle & Garden", "Burg und Garten");
    }
}
