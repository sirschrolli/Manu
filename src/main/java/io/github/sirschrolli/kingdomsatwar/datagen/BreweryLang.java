package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Brauerei und Brennerei (2.2): Braukessel, Gärfass, Brennblase, Sud, Getränke, Brände, Sterne und Rausch. */
final class BreweryLang {
    private BreweryLang() {}

    static void register(HeroLang.Text text) {
        // die Blöcke
        text.add("block.kingdomsatwar.brew_kettle", "Brew Kettle", "Braukessel");
        text.add("lore.kingdomsatwar.brew_kettle.1", "Over a fire: water, ingredients – let it boil", "Über Feuer: Wasser, Zutaten – kochen lassen");
        text.add("lore.kingdomsatwar.brew_kettle.2", "Fill the brew into glass bottles", "Den Sud in Glasflaschen abfüllen");
        text.add("lore.kingdomsatwar.brew_kettle.3", "Empty hand: what is inside", "Mit leerer Hand: was darin ist");
        text.add("block.kingdomsatwar.fermenting_barrel", "Fermenting Cask", "Gärfass");
        text.add("lore.kingdomsatwar.fermenting_barrel.1", "Brew ferments into a drink in one day", "Sud gärt darin in einem Tag zum Getränk");
        text.add("lore.kingdomsatwar.fermenting_barrel.2", "Wine, mead and spirits get better", "Wein, Met und Brände reifen darin nach");
        text.add("block.kingdomsatwar.still", "Still", "Brennblase");
        text.add("lore.kingdomsatwar.still.1", "Over a fire: two drinks become one spirit", "Über Feuer: aus zwei Getränken ein Brand");
        text.add("lore.kingdomsatwar.still.2", "Fill the spirit into a glass bottle", "Den Brand in eine Glasflasche abfüllen");
        // Zutat und Sud
        text.add("item.kingdomsatwar.roasted_barley", "Roasted Barley", "Geröstete Gerste");
        text.add("item.kingdomsatwar.brew_must", "Brew", "Sud");
        text.add("item.kingdomsatwar.brew_must.ale", "Ale Wort", "Bierwürze");
        text.add("item.kingdomsatwar.brew_must.wheat_beer", "Wheat Wort", "Weizenwürze");
        text.add("item.kingdomsatwar.brew_must.dark_beer", "Dark Wort", "Dunkle Würze");
        text.add("item.kingdomsatwar.brew_must.mead", "Honey Must", "Honigansatz");
        text.add("item.kingdomsatwar.brew_must.wine", "Grape Must", "Traubenmost");
        text.add("item.kingdomsatwar.brew_must.cider", "Apple Must", "Apfelmost");
        text.add("item.kingdomsatwar.brew_must.berry_wine", "Berry Must", "Beerenmost");
        text.add("item.kingdomsatwar.brew_must.cane_wine", "Cane Juice", "Zuckerrohrsaft");
        text.add("item.kingdomsatwar.brew_must.spoiled", "Spoiled Brew", "Gepanschter Sud");
        // Getränke und Brände
        String[][] drinks = {
                {"wheat_beer", "Wheat Beer", "Weizenbier", "Nimble hands: haste", "Flinke Hände: Eile"},
                {"dark_beer", "Dark Beer", "Dunkelbier", "Tough as malt: resistance", "Zäh wie Malz: Resistenz"},
                {"cider", "Cider", "Apfelwein", "Light-footed: speed", "Leichtfüßig: Tempo"},
                {"berry_wine", "Berry Wine", "Beerenwein", "Luck – richer loot", "Glück – reichere Beute"},
                {"cane_wine", "Cane Wine", "Zuckerrohrwein", "Sweet and springy: jump boost", "Süß und federnd: Sprungkraft"},
                {"grain_spirit", "Grain Spirit", "Kornbrand", "Strength II – strong stuff", "Stärke II – starkes Zeug"},
                {"brandy", "Brandy", "Weinbrand", "Regeneration II – warms from within", "Regeneration II – wärmt von innen"},
                {"fruit_spirit", "Fruit Brandy", "Obstler", "Speed II", "Tempo II"},
                {"honey_spirit", "Honey Liqueur", "Bärenfang", "Absorption II – sweet and strong", "Absorption II – süß und stark"},
        };
        for (String[] d : drinks) {
            text.add("item.kingdomsatwar." + d[0], d[1], d[2]);
            text.add("lore.kingdomsatwar." + d[0] + ".1", d[3], d[4]);
        }
        // der Braukessel
        text.add("block.kingdomsatwar.brew_kettle.no_water", "Fill the kettle with water first.", "Erst Wasser in den Kessel.");
        text.add("block.kingdomsatwar.brew_kettle.bottling", "The brew is being bottled – no more ingredients.",
                "Der Sud wird schon abgefüllt – keine Zutaten mehr.");
        text.add("block.kingdomsatwar.brew_kettle.emptied", "You tip out the kettle.", "Du kippst den Kessel aus.");
        text.add("block.kingdomsatwar.brew_kettle.empty", "The kettle is empty – fill it with a water bucket.",
                "Der Kessel ist leer – fülle ihn mit einem Wassereimer.");
        text.add("block.kingdomsatwar.brew_kettle.water", "Water %s/%s – now the ingredients", "Wasser %s/%s – jetzt die Zutaten hinein");
        text.add("block.kingdomsatwar.brew_kettle.spoiled", "Spoiled – these ingredients make no brew.", "Gepanscht – aus diesen Zutaten wird kein Sud.");
        text.add("block.kingdomsatwar.brew_kettle.cold", "cold – it needs fire below", "kalt – es braucht Feuer darunter");
        text.add("block.kingdomsatwar.brew_kettle.cooking", "boiling %s%%", "kocht %s %%");
        text.add("block.kingdomsatwar.brew_kettle.ready", "ready %s%% – bottle it!", "gar %s %% – abfüllen!");
        text.add("block.kingdomsatwar.brew_kettle.overdone", "overcooked %s%%", "verkocht %s %%");
        text.add("block.kingdomsatwar.brew_kettle.burnt", "burnt (%s%%)", "angebrannt (%s %%)");
        // die Brennblase
        text.add("block.kingdomsatwar.still.full", "The still is full.", "Die Brennblase ist voll.");
        text.add("block.kingdomsatwar.still.mixed", "The still doesn't mix – distil what's inside first.",
                "Die Brennblase mischt nicht – erst brennen, was darin ist.");
        text.add("block.kingdomsatwar.still.empty", "The still is empty – pour in a fermented drink.",
                "Die Brennblase ist leer – gieß ein vergorenes Getränk hinein.");
        text.add("block.kingdomsatwar.still.contents", "%s/%s for %s", "%s/%s für %s");
        text.add("block.kingdomsatwar.still.running", "distilling %s%%", "brennt %s %%");
        text.add("block.kingdomsatwar.still.needs_two", "needs two drinks", "braucht zwei Getränke");
        text.add("block.kingdomsatwar.still.ready", "%s× %s ready – take it with a glass bottle", "%s× %s fertig – mit einer Glasflasche abfüllen");
        text.add("tooltip.kingdomsatwar.brew_kettle.shift", "Hold Shift for the recipes", "Umschalt halten: die Rezepte");
        text.add("tooltip.kingdomsatwar.brew_kettle.recipes", "For three bottles:", "Für drei Flaschen:");
        text.add("tooltip.kingdomsatwar.brew_kettle.time", " · %s s", " · %s s");
        // Sterne und Fass
        text.add("tooltip.kingdomsatwar.brew.spoiled", "Spoiled – it turns to vinegar in the cask", "Gepanscht – im Gärfass wird er zu Essig");
        text.add("tooltip.kingdomsatwar.brew.ferments", "Ferments into %s in the fermenting cask", "Gärt im Gärfass zu %s");
        text.add("tooltip.kingdomsatwar.brew.fermenting", "Fermented: %s%%", "Gegoren: %s %%");
        text.add("tooltip.kingdomsatwar.brew.aged", "Fully aged", "Ausgereift");
        text.add("tooltip.kingdomsatwar.brew.aging", "Aging in the cask: %s%%", "Reift im Fass: %s %%");
        text.add("tooltip.kingdomsatwar.brew.can_age", "Gets better in the fermenting cask", "Wird im Gärfass besser");
        // der Rausch
        text.add("message.kingdomsatwar.tipsy.tipsy", "You feel tipsy.", "Du bist beschwipst.");
        text.add("message.kingdomsatwar.tipsy.drunk", "You are drunk!", "Du bist betrunken!");
        text.add("message.kingdomsatwar.tipsy.wasted", "You are blind drunk!", "Du bist sturzbetrunken!");
        text.add("message.kingdomsatwar.tipsy.poisoned", "Alcohol poisoning!", "Alkoholvergiftung!");
    }
}
