package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Schneiderei (2.2): Schneidertisch, Kapuze, Wappenrock, Umhang und die neuen Zubehörplätze. */
final class TailoringLang {
    private TailoringLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.tailor_table", "Tailor's Table", "Schneidertisch");
        text.add("lore.kingdomsatwar.tailor_table.1", "Garment and banner: colour and coat of arms", "Kleidung und Banner: Farbe und Wappen");
        text.add("lore.kingdomsatwar.tailor_table.2", "The banner stays – it is only the pattern", "Das Banner bleibt – es ist nur die Vorlage");
        text.add("container.kingdomsatwar.tailor_table", "Tailor's Table", "Schneidertisch");
        text.add("item.kingdomsatwar.hood", "Hood", "Kapuze");
        text.add("item.kingdomsatwar.tabard", "Tabard", "Wappenrock");
        text.add("item.kingdomsatwar.cloak", "Cloak", "Umhang");
        text.add("item.kingdomsatwar.garment.plain", "Without a coat of arms", "Ohne Wappen");
        text.add("item.kingdomsatwar.garment.arms", "Coat of arms with %s patterns", "Wappen mit %s Mustern");
        text.add("item.kingdomsatwar.garment.wear", "Right-click to wear · dye like leather", "Rechtsklick: anziehen · färben wie Leder");
        text.add("item.kingdomsatwar.garment.occupied", "You are already wearing one – take it off in the accessories window.",
                "Du trägst schon eins – leg es im Zubehörfenster ab.");
        text.add("accessory.kingdomsatwar.slot.hood", "Hood", "Kapuze");
        text.add("accessory.kingdomsatwar.slot.tabard", "Tabard", "Wappenrock");
        text.add("accessory.kingdomsatwar.slot.cloak", "Cloak", "Umhang");
        text.add("gui.kingdomsatwar.accessories.garment", "Wearing: %s", "Trägt: %s");
        text.add("gui.kingdomsatwar.accessories.garment_arms", "Wearing: %s with coat of arms", "Trägt: %s mit Wappen");
    }
}
