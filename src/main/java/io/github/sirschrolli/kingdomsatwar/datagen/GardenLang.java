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
        // die Hängenden Gärten (seit 2.0, Vorschau 36)
        text.add("building.kingdomsatwar.hanging_gardens", "Hanging Gardens", "Hängende Gärten");
        text.add("building.kingdomsatwar.hanging_gardens.description", "Four terraces full of flowers and water, and twenty beds for rare blooms. One per settlement",
                "Vier Terrassen voller Blumen und Wasser, zwanzig Beete für seltene Blüten. Einer je Siedlung");
        text.add("building.kingdomsatwar.hanging_gardens.design.0", "Terraces below a blue dome", "Terrassen unter blauer Kuppel");
        text.add("block.kingdomsatwar.purple_blossom_vine", "Purple Blossom Vine", "Violette Blütenranke");
        text.add("block.kingdomsatwar.pink_blossom_vine", "Pink Blossom Vine", "Rosa Blütenranke");
        text.add("block.kingdomsatwar.white_blossom_vine", "White Blossom Vine", "Weiße Blütenranke");
        text.add("block.kingdomsatwar.yellow_blossom_vine", "Yellow Blossom Vine", "Gelbe Blütenranke");
        text.add("lore.kingdomsatwar.blossom_vine.1", "Hangs down a wall as far as you like, and you can climb it", "Hängt an einer Wand herab, so weit du willst, und du kannst daran klettern");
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
