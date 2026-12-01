package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Räucherei und des Vorrats (2.2): Räucherkammer, Geräuchertes, Einmachglas, Essig, Eingemachtes und Knoblauchatem. */
final class PantryLang {
    private PantryLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.smokehouse", "Smokehouse", "Räucherkammer");
        text.add("lore.kingdomsatwar.smokehouse.1", "Over a lit campfire: smokes meat and fish", "Über einem Lagerfeuer: räuchert Fleisch und Fisch");
        text.add("lore.kingdomsatwar.smokehouse.2", "Nine hooks – smoked food is more filling", "Neun Haken – Geräuchertes sättigt mehr");
        text.add("lore.kingdomsatwar.smokehouse.3", "Beef, pork, poultry, game, fish and sausage", "Rind, Schwein, Geflügel, Wild, Fisch und Wurst");
        String[][] foods = {
                {"smoked_meat", "Smoked Meat", "Rauchfleisch", "Beef, mutton, poultry or game", "Rind, Hammel, Geflügel oder Wild"},
                {"smoked_ham", "Smoked Ham", "Räucherschinken", "Keeps for ages and fills you up", "Hält ewig und macht satt"},
                {"smoked_fish", "Smoked Fish", "Räucherfisch", "Golden and salty", "Goldgelb und salzig"},
                {"smoked_salmon", "Smoked Salmon", "Räucherlachs", "Thin slices, fine taste", "Dünne Scheiben, feiner Geschmack"},
                {"smoked_sausage", "Smoked Sausage", "Räucherwurst", "Smoked over beech wood", "Über Buchenholz geräuchert"},
                {"sauerkraut", "Sauerkraut", "Sauerkraut", "Regeneration – cabbage and salt", "Regeneration – Kohl und Salz"},
                {"pickled_beets", "Pickled Beetroot", "Eingelegte Rote Bete", "Haste – red and sour", "Eile – rot und sauer"},
                {"pickled_onions", "Pickled Onions", "Eingelegte Zwiebeln", "Night vision", "Nachtsicht"},
                {"pickled_garlic", "Pickled Garlic", "Eingelegter Knoblauch", "Garlic breath – vampires keep away", "Knoblauchatem – Vampire halten Abstand"},
                {"apple_sauce", "Apple Sauce", "Apfelmus", "Sweet and filling", "Süß und sättigend"},
                {"preserved_berries", "Preserved Berries", "Eingemachte Beeren", "Absorption – a sweet shield", "Absorption – ein süßer Schutz"},
                {"rollmops", "Rollmops", "Rollmops", "Water breathing – cures a hangover", "Wasseratmung – hilft gegen den Kater"},
        };
        for (String[] f : foods) {
            text.add("item.kingdomsatwar." + f[0], f[1], f[2]);
            text.add("lore.kingdomsatwar." + f[0] + ".1", f[3], f[4]);
        }
        text.add("item.kingdomsatwar.glass_jar", "Preserving Jar", "Einmachglas");
        text.add("item.kingdomsatwar.vinegar", "Vinegar", "Essig");
        text.add("lore.kingdomsatwar.vinegar.1", "Spoiled brew that turned sour in the cask", "Gepanschter Sud, im Gärfass sauer geworden");
        text.add("tooltip.kingdomsatwar.brew.souring", "Turning to vinegar: %s%%", "Wird zu Essig: %s %%");
        text.add("effect.kingdomsatwar.garlic_breath", "Garlic Breath", "Knoblauchatem");
        text.add("effect.kingdomsatwar.garlic_breath.description", "Vampires keep their distance – unless you attack them.",
                "Vampire halten Abstand – solange du sie nicht angreifst.");
        text.add("message.kingdomsatwar.vampire.garlic", "Garlic! You feel terribly sick.", "Knoblauch! Dir wird speiübel.");
        text.add("message.kingdomsatwar.tipsy.cured", "The rollmops clears your head.", "Der Rollmops macht den Kopf wieder klar.");
    }
}
