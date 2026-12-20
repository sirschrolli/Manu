package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der großen Küche (1.0 Beta 9): die drei Kochstellen, das Fenster mit seinen vier Minispielen, die Güten, die Welten, die
 * Fischgruppen und die einundsechzig Gerichte mit je einer Zeile Beschreibung.
 */
final class KitchenLang {
    private KitchenLang() {}

    static void register(HeroLang.Text text) {
        text.add("itemGroup.kingdomsatwar.kitchen", "Kitchen", "Küche");
        stations(text);
        window(text);
        dishes(text);
    }

    private static void stations(HeroLang.Text text) {
        text.add("block.kingdomsatwar.kitchen_stove", "Kitchen Stove", "Küchenherd");
        text.add("lore.kingdomsatwar.kitchen_stove.1", "Pot and pan: soups, stews and fried dishes", "Topf und Pfanne: Suppen, Eintöpfe und Gebratenes");
        text.add("lore.kingdomsatwar.kitchen_stove.2", "Stir and flip well – the better, the tastier", "Gut rühren und wenden – je besser, desto köstlicher");
        text.add("block.kingdomsatwar.bake_oven", "Bake Oven", "Backofen");
        text.add("lore.kingdomsatwar.bake_oven.1", "Bread, cakes, roasts and gratins", "Brot, Kuchen, Braten und Aufläufe");
        text.add("lore.kingdomsatwar.bake_oven.2", "Keep the heat just right", "Halte die Hitze genau richtig");
        text.add("block.kingdomsatwar.cutting_board", "Cutting Board", "Schneidebrett");
        text.add("lore.kingdomsatwar.cutting_board.1", "Salads, sushi and cold platters", "Salate, Sushi und kalte Platten");
        text.add("lore.kingdomsatwar.cutting_board.2", "Cut in rhythm, season just right", "Im Takt schneiden, genau richtig würzen");
        text.add("kitchen.kingdomsatwar.station.stove", "Kitchen Stove", "Küchenherd");
        text.add("kitchen.kingdomsatwar.station.oven", "Bake Oven", "Backofen");
        text.add("kitchen.kingdomsatwar.station.board", "Cutting Board", "Schneidebrett");
    }

    private static void window(HeroLang.Text text) {
        // die Spiele
        text.add("kitchen.kingdomsatwar.game.stir", "Stirring", "Rühren");
        text.add("kitchen.kingdomsatwar.game.heat", "Keeping the Heat", "Hitze halten");
        text.add("kitchen.kingdomsatwar.game.flip", "Flipping", "Wenden");
        text.add("kitchen.kingdomsatwar.game.chop", "Cutting & Seasoning", "Schneiden und Würzen");
        text.add("kitchen.kingdomsatwar.how.stir", "Follow the glowing spot with the spoon (move the mouse) – the closer, the better.",
                "Folge dem leuchtenden Punkt mit dem Löffel (Maus bewegen) – je näher, desto besser.");
        text.add("kitchen.kingdomsatwar.how.heat", "Hold the mouse button or space to fan the fire, let go to let it sink – keep the heat in the green field.",
                "Halte Maus- oder Leertaste, um das Feuer anzufachen, lass los, damit es sinkt – halte die Hitze im grünen Feld.");
        text.add("kitchen.kingdomsatwar.how.flip", "Click when the browning stands in the golden field – three times.",
                "Klicke, wenn die Bräune im goldenen Feld steht – dreimal.");
        text.add("kitchen.kingdomsatwar.how.chop", "Click when the knife is over the glowing mark – five cuts. Then hold to season and let go at the mark.",
                "Klicke, wenn das Messer über der leuchtenden Marke steht – fünf Schnitte. Dann zum Würzen halten und an der Marke loslassen.");
        text.add("kitchen.kingdomsatwar.hint.stir", "Move the mouse", "Maus bewegen");
        text.add("kitchen.kingdomsatwar.hint.heat", "Hold: more heat", "Halten: mehr Hitze");
        text.add("kitchen.kingdomsatwar.hint.flip", "Click: flip", "Klick: wenden");
        text.add("kitchen.kingdomsatwar.hint.chop", "Click: cut", "Klick: schneiden");
        text.add("kitchen.kingdomsatwar.hint.season", "Hold: season", "Halten: würzen");
        text.add("kitchen.kingdomsatwar.heat.right", "Just right", "Genau richtig");
        text.add("kitchen.kingdomsatwar.heat.cold", "Too cold", "Zu kalt");
        text.add("kitchen.kingdomsatwar.heat.hot", "Too hot", "Zu heiß");
        text.add("kitchen.kingdomsatwar.flip.perfect", "Perfect!", "Perfekt!");
        text.add("kitchen.kingdomsatwar.flip.good", "Good", "Gut");
        text.add("kitchen.kingdomsatwar.flip.close", "Close", "Knapp");
        text.add("kitchen.kingdomsatwar.flip.raw", "Too early", "Zu früh");
        text.add("kitchen.kingdomsatwar.flip.dark", "Too late", "Zu spät");
        text.add("kitchen.kingdomsatwar.flip.burnt", "Burnt!", "Angebrannt!");
        text.add("kitchen.kingdomsatwar.chop.perfect", "Perfect!", "Perfekt!");
        text.add("kitchen.kingdomsatwar.chop.good", "Good", "Gut");
        text.add("kitchen.kingdomsatwar.chop.close", "Close", "Knapp");
        text.add("kitchen.kingdomsatwar.chop.miss", "Missed", "Daneben");
        text.add("kitchen.kingdomsatwar.season.perfect", "Just right!", "Genau richtig!");
        text.add("kitchen.kingdomsatwar.season.good", "Good", "Gut");
        text.add("kitchen.kingdomsatwar.season.little", "A bit bland", "Etwas fad");
        text.add("kitchen.kingdomsatwar.season.much", "A bit salty", "Etwas salzig");
        text.add("kitchen.kingdomsatwar.season.bland", "Bland", "Fad");
        text.add("kitchen.kingdomsatwar.season.over", "Too salty!", "Versalzen!");
        // die Güten
        text.add("kitchen.kingdomsatwar.quality.simple", "Simple", "Einfach");
        text.add("kitchen.kingdomsatwar.quality.good", "Good", "Gut");
        text.add("kitchen.kingdomsatwar.quality.delicious", "Delicious", "Köstlich");
        text.add("kitchen.kingdomsatwar.quality.masterful", "Masterful", "Meisterhaft");
        // die Welten
        text.add("kitchen.kingdomsatwar.world.overworld", "Overworld", "Oberwelt");
        text.add("kitchen.kingdomsatwar.world.nether", "The Nether", "Nether");
        text.add("kitchen.kingdomsatwar.world.end", "End & Void", "End & Leere");
        text.add("kitchen.kingdomsatwar.world.shadow", "Shadow World", "Schattenwelt");
        text.add("kitchen.kingdomsatwar.world.fae", "Fae Realm", "Feenreich");
        text.add("kitchen.kingdomsatwar.world.sea", "Primal Sea", "Urmeer");
        text.add("kitchen.kingdomsatwar.world.abyss", "The Abyss", "Abgrund");
        text.add("kitchen.kingdomsatwar.world.legend", "Legendary", "Legendär");
        // die Fische
        text.add("kitchen.kingdomsatwar.fish.freshwater", "Freshwater fish", "Süßwasserfisch");
        text.add("kitchen.kingdomsatwar.fish.cave", "Cave fish", "Höhlenfisch");
        text.add("kitchen.kingdomsatwar.fish.sea", "Sea fish", "Meeresfisch");
        text.add("kitchen.kingdomsatwar.fish.primal", "Primal sea fish", "Urmeerfisch");
        text.add("kitchen.kingdomsatwar.fish.deep", "Deep-sea fish", "Tiefseefisch");
        text.add("kitchen.kingdomsatwar.fish.lava", "Lava fish", "Lavafisch");
        text.add("kitchen.kingdomsatwar.fish.end", "End fish", "Endfisch");
        text.add("kitchen.kingdomsatwar.fish.shadow", "Shadow fish", "Schattenfisch");
        text.add("kitchen.kingdomsatwar.fish.fae", "Fae fish", "Feenfisch");
        text.add("kitchen.kingdomsatwar.fish.abyss", "Abyss fish", "Abgrundfisch");
        text.add("kitchen.kingdomsatwar.fish.shellfish", "Seafood", "Meeresfrüchte");
        text.add("kitchen.kingdomsatwar.fish.any", "Any fish", "Ein Fisch");
        text.add("kitchen.kingdomsatwar.fish.legendary", "A legendary fish", "Ein legendärer Fisch");
        text.add("kitchen.kingdomsatwar.fish_tooltip", "Kitchen: %s", "Küche: %s");
        text.add("kitchen.kingdomsatwar.fish_hint", "Use the arrows to pick which fish goes in", "Mit den Pfeilen wählst du, welcher Fisch hineinkommt");
        text.add("kitchen.kingdomsatwar.fish_bonus", "A rarer fish makes the dish better", "Ein seltener Fisch macht das Gericht besser");
        // das Fenster
        text.add("kitchen.kingdomsatwar.have", "In your bag: %s · needed: %s", "Im Gepäck: %s · gebraucht: %s");
        text.add("kitchen.kingdomsatwar.filling", "Very filling", "Sehr sättigend");
        text.add("kitchen.kingdomsatwar.portions", "Makes %s", "Ergibt %s");
        text.add("kitchen.kingdomsatwar.cook", "Cook!", "Kochen!");
        text.add("kitchen.kingdomsatwar.waiting", "…", "…");
        text.add("kitchen.kingdomsatwar.title_dish", "%s – %s", "%s – %s");
        text.add("kitchen.kingdomsatwar.step", "%s/%s · %s", "%s/%s · %s");
        text.add("kitchen.kingdomsatwar.escape", "Esc: stop (costs nothing)", "Esc: aufhören (kostet nichts)");
        text.add("kitchen.kingdomsatwar.points", "%s: %s points", "%s: %s Punkte");
        text.add("kitchen.kingdomsatwar.result", "%s× %s · %s points", "%s× %s · %s Punkte");
        text.add("kitchen.kingdomsatwar.again", "Click: back to the recipes", "Klick: zurück zu den Rezepten");
        text.add("kitchen.kingdomsatwar.done", "Cooked %s× %s – %s!", "%s× %s gekocht – %s!");
        text.add("kitchen.kingdomsatwar.missing", "Some ingredients are missing", "Es fehlen Zutaten");
        text.add("kitchen.kingdomsatwar.away", "You walked away from the kitchen", "Du bist von der Kochstelle weggegangen");
        text.add("kitchen.kingdomsatwar.rushed", "Too hasty – nothing came of it", "Zu hastig – daraus ist nichts geworden");
        text.add("kitchen.kingdomsatwar.tooltip.food", "Food %s · saturation %s", "Nährwert %s · Sättigung %s");
    }

    private static void dishes(HeroLang.Text text) {
        // Oberwelt: Fisch
        dish(text, "river_fish_soup", "River Fish Soup", "Flussfischsuppe", "A golden broth with river fish and potatoes",
                "Goldene Brühe mit Flussfisch und Kartoffeln");
        dish(text, "fish_meuniere", "Fish Meunière", "Fisch nach Müllerin Art", "Floured and fried in brown butter",
                "In Mehl gewendet, in brauner Butter gebraten");
        dish(text, "salt_crusted_fish", "Salt-Crusted Fish", "Fisch in Salzkruste", "Baked in a shell of salt – cracked open at the table",
                "In einem Panzer aus Salz gebacken – bei Tisch aufgebrochen");
        dish(text, "seafood_stew", "Seafood Stew", "Meeresfrüchtetopf", "Shrimp and mussels in a red tomato broth",
                "Garnelen und Muscheln in roter Tomatenbrühe");
        dish(text, "mussels_in_wine", "Mussels in White Wine", "Muscheln in Weißwein", "Steamed with garlic until the shells open",
                "Mit Knoblauch gedünstet, bis die Schalen aufgehen");
        dish(text, "seafood_skewer", "Seafood Skewer", "Meeresfrüchtespieß", "Grilled seafood on a stick, with garlic",
                "Gegrillte Meeresfrüchte am Spieß, mit Knoblauch");
        dish(text, "sushi_platter", "Sushi Platter", "Sushiplatte", "Rolls and nigiri on a wooden board", "Maki und Nigiri auf dem Holzbrett");
        dish(text, "deep_sea_glow_soup", "Deep-Sea Glow Soup", "Tiefsee-Leuchtsuppe", "Glows like the lanterns of the deep",
                "Leuchtet wie die Laternen der Tiefe");
        dish(text, "cave_fish_pan", "Cave Fish with Mushrooms", "Höhlenfisch-Pilzpfanne", "Pale cave fish, fried with brown mushrooms",
                "Bleicher Höhlenfisch, mit braunen Pilzen gebraten");
        dish(text, "fish_cakes", "Fish Cakes", "Fischfrikadellen", "Any fish will do – three to a batch", "Jeder Fisch taugt – drei auf einmal");
        dish(text, "smoked_fish_salad", "Smoked Fish Salad", "Räucherfischsalat", "Smoked fish on crisp cabbage with onion",
                "Räucherfisch auf knackigem Kohl mit Zwiebel");
        dish(text, "fish_pie", "Fish Pie", "Fischpastete", "The fish heads look up at the stars", "Die Fischköpfe schauen zu den Sternen hinauf");
        dish(text, "pickled_fish", "Pickled Fish", "Eingelegter Fisch", "Rolled up in vinegar with onion rings", "Gerollt, in Essig mit Zwiebelringen");
        // Oberwelt: Fleisch, Gemüse, Gebäck
        dish(text, "goulash", "Goulash", "Gulasch", "Beef stewed with onions and tomato", "Rindfleisch, mit Zwiebeln und Tomate geschmort");
        dish(text, "potato_soup", "Potato Soup", "Kartoffelsuppe", "Creamy, with carrots and bacon", "Sämig, mit Karotten und Speck");
        dish(text, "onion_soup", "Onion Soup", "Zwiebelsuppe", "Topped with bread and melted cheese", "Mit Brot und geschmolzenem Käse überbacken");
        dish(text, "fried_potatoes", "Fried Potatoes", "Bratkartoffeln", "Crisp from the pan, with onion and bacon",
                "Knusprig aus der Pfanne, mit Zwiebel und Speck");
        dish(text, "schnitzel", "Schnitzel", "Schnitzel", "Breaded and fried golden", "Paniert und goldbraun gebraten");
        dish(text, "pancakes", "Pancakes", "Pfannkuchen", "A stack of three with butter and syrup", "Ein Stapel aus dreien, mit Butter und Sirup");
        dish(text, "venison_ragout", "Venison Ragout", "Hirschragout", "Venison braised in red wine with mushrooms",
                "Wildbret, in Rotwein mit Pilzen geschmort");
        dish(text, "truffle_risotto", "Truffle Risotto", "Trüffelrisotto", "Creamy rice with cheese and shaved truffle",
                "Cremiger Reis mit Käse und gehobeltem Trüffel");
        dish(text, "cabbage_rolls", "Cabbage Rolls", "Kohlrouladen", "Filled with meat and rice, baked in tomato sauce",
                "Mit Fleisch und Reis gefüllt, in Tomatensoße gebacken");
        dish(text, "roast_chicken", "Roast Chicken", "Brathähnchen", "Golden and crisp, with garlic and potatoes",
                "Goldbraun und knusprig, mit Knoblauch und Kartoffeln");
        dish(text, "roast_pork", "Roast Pork", "Schweinebraten", "With crackling and dark ale gravy", "Mit Kruste und dunkler Biersoße");
        dish(text, "farmhouse_bread", "Farmhouse Bread", "Bauernbrot", "A round loaf with a crisp crust", "Ein runder Laib mit knuspriger Kruste");
        dish(text, "onion_tart", "Onion Tart", "Zwiebelkuchen", "Onions and egg in a short crust", "Zwiebeln und Ei auf Mürbeteig");
        dish(text, "apple_strudel", "Apple Strudel", "Apfelstrudel", "Thin pastry, apples and a dusting of sugar", "Hauchdünner Teig, Äpfel, Puderzucker");
        dish(text, "cheesecake", "Cheesecake", "Käsekuchen", "Creamy, with berry sauce on top", "Cremig, mit Beerensoße obenauf");
        dish(text, "honey_cake", "Honey Cake", "Honigkuchen", "Soaked in honey glaze", "Mit Honigglasur getränkt");
        dish(text, "farmers_salad", "Farmer's Salad", "Bauernsalat", "Cabbage, tomato, onion and cheese", "Kohl, Tomate, Zwiebel und Käse");
        dish(text, "bread_platter", "Snack Board", "Brotzeitbrett", "Bread, cheese and smoked ham", "Brot, Käse und Räucherschinken");
        dish(text, "fruit_salad", "Fruit Salad", "Obstsalat", "Apple, melon, berries and grapes", "Apfel, Melone, Beeren und Trauben");
        // Nether
        dish(text, "ember_fish_stew", "Ember Fish Stew", "Glutfisch-Eintopf", "Lava fish and ember peppers – it burns twice",
                "Lavafisch und Glutschoten – es brennt zweimal");
        dish(text, "grilled_lava_fish", "Grilled Lava Fish", "Gegrillter Lavafisch", "Grilled over its own heat", "Über der eigenen Glut gegrillt");
        dish(text, "nether_fungus_pan", "Nether Fungus Pan", "Netherpilzpfanne", "Crimson and warped fungus with meat",
                "Karmesin- und Wirrpilz mit Fleisch");
        dish(text, "ember_bread", "Ember Bread", "Glutbrot", "Baked with blaze powder – it still glows inside",
                "Mit Lohenstaub gebacken – innen glüht es noch");
        dish(text, "fire_fish_tartare", "Fire Fish Tartare", "Feuerfisch-Tatar", "Raw lava fish, chopped with ember pepper",
                "Roher Lavafisch, mit Glutschote gehackt");
        // End und Leere
        dish(text, "star_sushi", "Star Sushi", "Sternensushi", "End fish and starfruit, rolled in seaweed", "Endfisch und Sternfrucht in Seetang gerollt");
        dish(text, "chorus_gratin", "Chorus Gratin", "Chorusauflauf", "Chorus fruit and potato under a cheese crust",
                "Chorusfrucht und Kartoffel unter Käsekruste");
        dish(text, "float_berry_compote", "Float Berry Compote", "Schwebebeerenkompott", "So light it almost lifts the spoon",
                "So leicht, dass es fast den Löffel hebt");
        dish(text, "starfruit_salad", "Starfruit Salad", "Sternfruchtsalat", "Slices of starfruit on float berries", "Sternfruchtscheiben auf Schwebebeeren");
        dish(text, "void_fish_pan", "Void Fish with Ender Shrooms", "Leerenfisch-Pfanne", "A fish from the void, fried with ender shrooms",
                "Ein Fisch aus der Leere, mit Enderpilzen gebraten");
        dish(text, "ender_shroom_soup", "Ender Shroom Soup", "Enderpilzsuppe", "Murky green, with pieces of chorus", "Trübgrün, mit Chorusstückchen");
        // Schattenwelt
        dish(text, "shadow_fish_stew", "Shadow Fish Stew", "Schattenfisch-Eintopf", "Shadow tubers, duskgrain and a dark fish",
                "Schattenknollen, Dämmerkorn und ein dunkler Fisch");
        dish(text, "soul_berry_pancakes", "Soul Berry Pancakes", "Seelenbeer-Pfannkuchen", "Duskgrain batter with glowing soul berries",
                "Teig aus Dämmerkorn mit leuchtenden Seelenbeeren");
        dish(text, "tuber_gratin", "Tuber Gratin", "Knollengratin", "Shadow tubers baked under cheese", "Schattenknollen, unter Käse gebacken");
        dish(text, "shadow_fish_carpaccio", "Shadow Fish Carpaccio", "Schattenfisch-Carpaccio", "Paper-thin slices with soul berries",
                "Hauchdünne Scheiben mit Seelenbeeren");
        // Feenreich
        dish(text, "fae_fish_blossom_butter", "Fae Fish in Blossom Butter", "Feenfisch in Blütenbutter", "Fried in butter with moonbell and fae dust",
                "In Butter mit Mondglöckchen und Feenstaub gebraten");
        dish(text, "fae_berry_cold_soup", "Fae Berry Cold Soup", "Feenbeer-Kaltschale", "Chilled, sweet and pink", "Gekühlt, süß und rosa");
        dish(text, "moon_cake", "Moon Tart", "Mondtorte", "A golden crescent on a night-blue tart", "Eine goldene Mondsichel auf nachtblauer Torte");
        dish(text, "blossom_salad", "Blossom Salad", "Blütensalat", "Fae roses, lantern mushrooms and berries", "Feenrosen, Laternenpilze und Beeren");
        dish(text, "fae_fish_pie", "Fae Fish Pie", "Feenfisch-Pastete", "A rosy crust, sprinkled with fae dust", "Rosige Kruste, mit Feenstaub bestreut");
        // Urmeer
        dish(text, "primal_fish_pot", "Primal Sea Fish Pot", "Urmeer-Fischtopf", "Fish, giant kelp and sea grapes", "Fisch, Riesentang und Meertrauben");
        dish(text, "crab_cakes", "Crab Cakes", "Krabbenküchlein", "Three golden cakes of crab meat", "Drei goldene Küchlein aus Krabbenfleisch");
        dish(text, "primal_sashimi", "Primal Sea Sashimi", "Urmeer-Sashimi", "Raw slices with sea grapes", "Rohe Scheiben mit Meertrauben");
        dish(text, "primal_paella", "Primal Sea Paella", "Urmeer-Paella", "Saffron rice with seafood and fish", "Safranreis mit Meeresfrüchten und Fisch");
        dish(text, "kelp_wraps", "Giant Kelp Wraps", "Riesentang-Wickel", "Rice and crab rolled in giant kelp", "Reis und Krabbe in Riesentang gewickelt");
        // Abgrund
        dish(text, "abyss_fish_ragout", "Abyss Fish Ragout", "Abgrundfisch-Ragout", "Dark and hearty, with chaos beans",
                "Dunkel und kräftig, mit Chaosbohnen");
        dish(text, "fried_abyss_fish", "Fried Abyss Fish", "Gebratener Abgrundfisch", "Breaded, salted and crisp", "Paniert, gesalzen und knusprig");
        dish(text, "chaos_bean_bake", "Chaos Bean Bake", "Chaosbohnen-Auflauf", "Chaos beans and potato under cheese",
                "Chaosbohnen und Kartoffel unter Käse");
        // die Legende
        dish(text, "royal_fish_feast", "Royal Fish Feast", "Königliches Fischfestmahl", "A legendary fish with truffle and wine – a feast for four",
                "Ein legendärer Fisch mit Trüffel und Wein – ein Festmahl für vier");
    }

    private static void dish(HeroLang.Text text, String id, String en, String de, String loreEn, String loreDe) {
        text.add("item.kingdomsatwar." + id, en, de);
        text.add("lore.kingdomsatwar." + id + ".1", loreEn, loreDe);
    }
}
