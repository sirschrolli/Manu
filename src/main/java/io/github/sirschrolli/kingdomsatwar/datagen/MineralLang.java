package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Erze von 2.0: Mithril, Steinsalz, Rosenquarz, Seesilber, Chaoseisen, die Mithrilwerkzeuge, die Salzspeisen und der Rucksack. */
final class MineralLang {
    private MineralLang() {}

    private static void item(HeroLang.Text text, String id, String english, String deutsch) {
        text.add("item.kingdomsatwar." + id, english, deutsch);
    }

    private static void block(HeroLang.Text text, String id, String english, String deutsch) {
        text.add("block.kingdomsatwar." + id, english, deutsch);
    }

    static void register(HeroLang.Text text) {
        block(text, "mithril_ore", "Mithril Ore", "Mithrilerz");
        block(text, "deepslate_mithril_ore", "Deepslate Mithril Ore", "Tiefenschiefer-Mithrilerz");
        item(text, "raw_mithril", "Raw Mithril", "Rohes Mithril");
        item(text, "mithril_ingot", "Mithril Ingot", "Mithrilbarren");
        item(text, "mithril_nugget", "Mithril Nugget", "Mithrilklumpen");
        block(text, "mithril_block", "Block of Mithril", "Mithrilblock");
        item(text, "mithril_sword", "Mithril Sword", "Mithrilschwert");
        item(text, "mithril_pickaxe", "Mithril Pickaxe", "Mithrilspitzhacke");
        item(text, "mithril_axe", "Mithril Axe", "Mithrilaxt");
        item(text, "mithril_shovel", "Mithril Shovel", "Mithrilschaufel");
        item(text, "mithril_hoe", "Mithril Hoe", "Mithrilhacke");
        block(text, "rock_salt_ore", "Rock Salt Ore", "Steinsalzerz");
        block(text, "deepslate_rock_salt_ore", "Deepslate Rock Salt Ore", "Tiefenschiefer-Steinsalzerz");
        item(text, "salt", "Salt", "Salz");
        block(text, "salt_block", "Block of Salt", "Salzblock");
        block(text, "rose_quartz_ore", "Rose Quartz Ore", "Rosenquarzerz");
        item(text, "rose_quartz", "Rose Quartz", "Rosenquarz");
        block(text, "rose_quartz_block", "Block of Rose Quartz", "Rosenquarzblock");
        block(text, "sea_silver_ore", "Sea Silver Ore", "Seesilbererz");
        item(text, "raw_sea_silver", "Raw Sea Silver", "Rohes Seesilber");
        item(text, "sea_silver_ingot", "Sea Silver Ingot", "Seesilberbarren");
        block(text, "sea_silver_block", "Block of Sea Silver", "Seesilberblock");
        block(text, "chaos_iron_ore", "Chaos Iron Ore", "Chaoseisenerz");
        item(text, "raw_chaos_iron", "Raw Chaos Iron", "Rohes Chaoseisen");
        item(text, "chaos_iron_ingot", "Chaos Iron Ingot", "Chaoseisenbarren");
        block(text, "chaos_iron_block", "Block of Chaos Iron", "Chaoseisenblock");
        item(text, "salted_fish", "Salted Fish", "Salzfisch");
        item(text, "cured_meat", "Cured Meat", "Pökelfleisch");
        item(text, "salted_potatoes", "Salted Potatoes", "Salzkartoffeln");
        // der Rucksack (2.0)
        item(text, "reinforced_leather", "Reinforced Leather", "Verstärktes Leder");
        item(text, "backpack", "Backpack", "Rucksack");
        item(text, "large_backpack", "Large Backpack", "Großer Rucksack");
        item(text, "backpack_upgrade", "Backpack Extension", "Rucksack-Erweiterung");
        text.add("lore.kingdomsatwar.backpack_upgrade.1", "Smithing table: extension + backpack + reinforced leather",
                "Schmiedetisch: Erweiterung + Rucksack + verstärktes Leder");
        text.add("lore.kingdomsatwar.backpack_upgrade.2", "makes the large backpack (54 slots, contents stay)",
                "ergibt den großen Rucksack (54 Plätze, Inhalt bleibt)");
        text.add("item.kingdomsatwar.backpack.slots", "%1$s / %2$s slots used", "%1$s / %2$s Plätze belegt");
        text.add("item.kingdomsatwar.backpack.hint", "Right-click: open · Sneak + right-click: wear on your back",
                "Rechtsklick: öffnen · Schleichen + Rechtsklick: auf den Rücken");
    }
}
