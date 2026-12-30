package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der großen Küche (1.0 Beta 9): die drei Kochstellen, das Fenster mit seinen vier Minispielen, die Güten, die Welten, die
 * Fischgruppen und die Gerichte mit je einer Zeile Beschreibung – einundsechzig seit Beta 9, fünfzig weitere seit Beta 10.
 */
final class KitchenLang {
    private KitchenLang() {}

    static void register(HeroLang.Text text) {
        text.add("itemGroup.kingdomsatwar.kitchen", "Kitchen", "Küche");
        stations(text);
        window(text);
        dishes(text);
        CastleKitchenLang.register(text);
    }

    private static void stations(HeroLang.Text text) {
        text.add("block.kingdomsatwar.kitchen_stove", "Kitchen Stove", "Küchenherd");
        text.add("lore.kingdomsatwar.kitchen_stove.1", "Pot and pan: meat, fish, soups, stews, tea and punch",
                "Topf und Pfanne: Fleisch, Fisch, Suppen, Eintöpfe, Tee und Punsch");
        text.add("lore.kingdomsatwar.kitchen_stove.2", "Stir and flip well – the better, the tastier", "Gut rühren und wenden – je besser, desto köstlicher");
        text.add("block.kingdomsatwar.bake_oven", "Bake Oven", "Backofen");
        text.add("lore.kingdomsatwar.bake_oven.1", "Bread, cakes, baked potatoes, roasts and gratins", "Brot, Kuchen, Ofenkartoffeln, Braten und Aufläufe");
        text.add("lore.kingdomsatwar.bake_oven.2", "Keep the heat just right", "Halte die Hitze genau richtig");
        text.add("block.kingdomsatwar.cutting_board", "Cutting Board", "Schneidebrett");
        text.add("lore.kingdomsatwar.cutting_board.1", "Salads, sushi, cold platters and juices", "Salate, Sushi, kalte Platten und Säfte");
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
        // das aufgeschlagene Kochbuch (2.0)
        text.add("kitchen.kingdomsatwar.search", "Search …", "Suchen …");
        text.add("kitchen.kingdomsatwar.recipe_missing.short", "Recipe still missing", "Rezept fehlt noch");
        text.add("kitchen.kingdomsatwar.page", "%s / %s", "%s / %s");
        text.add("kitchen.kingdomsatwar.saturation", "+%s", "+%s");
        text.add("kitchen.kingdomsatwar.pieces", "For the table: %s pieces to share", "Für die Tafel: %s Stücke zum Teilen");
        text.add("kitchen.kingdomsatwar.tab.all", "All recipes", "Alle Rezepte");
        text.add("kitchen.kingdomsatwar.tab.ready", "Ready to cook", "Jetzt kochbar");
        text.add("kitchen.kingdomsatwar.tab.favourites", "Favourites", "Lieblinge");
        text.add("kitchen.kingdomsatwar.tab.count", "%s recipes", "%s Rezepte");
        text.add("kitchen.kingdomsatwar.tab.count_one", "%s recipe", "%s Rezept");
        text.add("kitchen.kingdomsatwar.home.short", "Simple", "Einfach");
        text.add("kitchen.kingdomsatwar.none_ready", "You do not have the ingredients for anything here yet", "Dafür fehlen dir hier noch überall Zutaten");
        text.add("kitchen.kingdomsatwar.none_favourite", "No favourites yet – click the ribbon on a recipe", "Noch keine Lieblinge – klicke bei einem Rezept auf das Bändchen");
        text.add("kitchen.kingdomsatwar.none_found", "Nothing found", "Nichts gefunden");
        text.add("kitchen.kingdomsatwar.favourite.add", "Mark as a favourite", "Als Liebling merken");
        text.add("kitchen.kingdomsatwar.favourite.remove", "No longer a favourite", "Nicht mehr als Liebling merken");
        // der gedeckte Tisch (2.0)
        text.add("block.kingdomsatwar.served_dish", "Laid Table", "Gedeckter Tisch");
        text.add("kitchen.kingdomsatwar.table.full", "You are full", "Du bist satt");
        text.add("kitchen.kingdomsatwar.table.started", "Someone has already eaten from it – finish it at the table", "Davon wurde schon gegessen – esst den Rest am Tisch");
        text.add("kitchen.kingdomsatwar.table.no_room", "There is no room left here", "Hier ist kein Platz mehr");
        text.add("kitchen.kingdomsatwar.tooltip.shared", "For the table: %s pieces, everyone who joins in gets the effect", "Für die Tafel: %s Stücke, die Wirkung bekommt jeder, der mitisst");
        text.add("kitchen.kingdomsatwar.tooltip.serve", "Sneak and right-click: set it down", "Schleichen und Rechtsklick: hinstellen");
        // die einfache Küche (seit 1.1): was es bis dahin aus Werkbank und Ofen gab
        text.add("kitchen.kingdomsatwar.home", "Simple Cooking", "Einfache Küche");
        text.add("kitchen.kingdomsatwar.home.elsewhere", "Food is now cooked at the kitchen stations: %s", "Gekocht wird jetzt an den Kochstellen: %s");
        text.add("kitchen.kingdomsatwar.home.instead", "%s is now made at a kitchen station: %s", "%s gibt es jetzt an der Kochstelle: %s");
        text.add("kitchen.kingdomsatwar.home.with", "%s (%s)", "%s (%s)");
        text.add("kitchen.kingdomsatwar.how.quick.flip", "Click when the browning stands in the golden field – once for each side.",
                "Klicke, wenn die Bräune im goldenen Feld steht – für jede Seite einmal.");
        text.add("kitchen.kingdomsatwar.how.quick.chop", "Click when the knife is over the glowing mark – three cuts.",
                "Klicke, wenn das Messer über der leuchtenden Marke steht – drei Schnitte.");
        text.add("kitchen.kingdomsatwar.home.amount", "Amount", "Menge");
        text.add("kitchen.kingdomsatwar.home.all", "all", "alles");
        text.add("kitchen.kingdomsatwar.home.amount_hint", "Arrows or mouse wheel, with Shift in tens", "Pfeile oder Mausrad, mit Umschalt in Zehnern");
        text.add("kitchen.kingdomsatwar.home.done", "%s× %s ready", "%s× %s fertig");
        text.add("kitchen.kingdomsatwar.home.lost", "%s went wrong", "%s misslungen");
        text.add("kitchen.kingdomsatwar.home.more", "%s extra – well cooked!", "%s mehr – gut gekocht!");
        text.add("kingdomsatwar.configuration.campfireCooksFood", "Campfire cooks food", "Lagerfeuer gart Essen");
        text.add("kingdomsatwar.configuration.campfireCooksFood.tooltip",
                "Food can still be cooked on a campfire, as in Minecraft. Off: only at the stove, the grill, the stone oven and the other cooking tables.",
                "Am Lagerfeuer wird Essen gar wie in Minecraft. Aus: nur an Herd, Grill, Steinofen und den anderen Kochtischen.");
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
        moreDishes(text);
    }

    /** Noch mehr Essen (1.0 Beta 10): fünfzig Gerichte, Süßes und Getränke aus den neuen Pflanzen der Welten. */
    private static void moreDishes(HeroLang.Text text) {
        // Oberwelt: Erdbeeren und Minze
        dish(text, "roast_lamb_mint", "Roast Lamb with Mint", "Lammbraten mit Minze", "A leg of lamb with garlic, potatoes and fresh mint",
                "Lammkeule mit Knoblauch, Kartoffeln und frischer Minze");
        dish(text, "herb_quark_potatoes", "Herb Quark with Potatoes", "Kräuterquark mit Pellkartoffeln", "Cool quark with mint and onion",
                "Kühler Quark mit Minze und Zwiebel");
        dish(text, "bratwurst_sauerkraut", "Bratwurst with Sauerkraut", "Bratwurst mit Sauerkraut", "Two crisp sausages on sour cabbage",
                "Zwei knusprige Würste auf saurem Kraut");
        dish(text, "tarte_flambee", "Tarte Flambée", "Flammkuchen", "Thin and crisp, with cream, onions and bacon",
                "Dünn und knusprig, mit Creme, Zwiebeln und Speck");
        dish(text, "strawberry_cake", "Strawberry Cake", "Erdbeertorte", "Sponge, cream and a ring of strawberries", "Biskuit, Sahne und ein Kranz Erdbeeren");
        dish(text, "kaiserschmarrn", "Kaiserschmarrn", "Kaiserschmarrn", "Torn pancake with raisins and powdered sugar",
                "Zerrissener Pfannkuchen mit Rosinen und Puderzucker");
        dish(text, "mint_tea", "Mint Tea", "Minztee", "Fresh mint, sweetened – drink it any time", "Frische Minze, gesüßt – trinkt man immer");
        dish(text, "strawberry_milk", "Strawberry Milk", "Erdbeermilch", "Pink, sweet and cold", "Rosa, süß und kalt");
        // Nether: Feuerfeigen und Aschenlauch
        dish(text, "hoglin_roast_figs", "Hoglin Roast with Fire Figs", "Glutkeilerbraten mit Feuerfeigen", "A dark, crusty roast with glowing figs",
                "Ein dunkler Braten mit Kruste und glühenden Feigen");
        dish(text, "ash_leek_soup", "Ash Leek Soup", "Aschenlauchsuppe", "Grey, sharp and warming", "Grau, scharf und wärmend");
        dish(text, "inferno_skewer", "Inferno Skewer", "Höllenspieß", "Meat, ember pepper and ash leek over the fire",
                "Fleisch, Glutschote und Aschenlauch über dem Feuer");
        dish(text, "nether_wart_risotto", "Nether Wart Risotto", "Netherwarzen-Risotto", "Creamy rice with wart and crimson fungus",
                "Cremiger Reis mit Warze und Karmesinpilz");
        dish(text, "fire_fig_tart", "Fire Fig Tart", "Feuerfeigentarte", "Glowing figs on a golden crust", "Glühende Feigen auf goldenem Boden");
        dish(text, "fig_punch", "Fig Punch", "Feigenpunsch", "Hot and fruity – the heat can't touch you", "Heiß und fruchtig – die Hitze kann dir nichts");
        dish(text, "blaze_caramels", "Blaze Caramels", "Lohenkaramell", "Sweet, sticky and sparkling with embers", "Süß, klebrig und voller Glutfunken");
        // End und Leere: Sternanis und Perlzwiebeln
        dish(text, "pearl_onion_stew", "Pearl Onion Stew", "Perlzwiebel-Schmortopf", "Beef braised with pearl onions and chorus",
                "Rindfleisch mit Perlzwiebeln und Chorus geschmort");
        dish(text, "glazed_pearl_onions", "Glazed Pearl Onions", "Glasierte Perlzwiebeln", "Golden in honey – they bounce on the plate",
                "Golden in Honig – sie hüpfen auf dem Teller");
        dish(text, "star_anise_chicken", "Star Anise Chicken", "Sternanis-Huhn", "Honey-glazed chicken with rice and star anise",
                "Huhn mit Honigglasur, Reis und Sternanis");
        dish(text, "void_fish_curry", "Void Fish Curry", "Leerenfisch-Curry", "Golden curry with void fish and star anise",
                "Goldenes Curry mit Leerenfisch und Sternanis");
        dish(text, "star_anise_cookies", "Star Anise Cookies", "Sternanis-Kekse", "Six little stars with icing", "Sechs kleine Sterne mit Zuckerguss");
        dish(text, "chorus_lemonade", "Chorus Lemonade", "Choruslimonade", "Fizzy and light – you almost float", "Prickelnd und leicht – man schwebt fast");
        dish(text, "star_punch", "Star Punch", "Sternenpunsch", "Deep blue with golden sparks", "Tiefblau mit goldenen Funken");
        // Schattenwelt: Mondkürbis und Schattenpflaumen
        dish(text, "moon_squash_soup", "Moon Squash Soup", "Mondkürbissuppe", "Pale and creamy as moonlight", "Bleich und cremig wie Mondlicht");
        dish(text, "stuffed_moon_squash", "Stuffed Moon Squash", "Gefüllter Mondkürbis", "Filled with rice, tuber and mutton",
                "Gefüllt mit Reis, Knolle und Hammel");
        dish(text, "umbrer_stew", "Umbran Stew", "Umbrer-Eintopf", "The hearty stew of the Umbran villages", "Der kräftige Eintopf der Umbrer-Dörfer");
        dish(text, "duskgrain_flatbread", "Duskgrain Flatbread", "Dämmerkorn-Fladen", "Flat, dark and baked on hot stone",
                "Flach, dunkel und auf heißem Stein gebacken");
        dish(text, "shadow_plum_dumplings", "Shadow Plum Dumplings", "Schattenpflaumenknödel", "A whole plum in every dumpling, rolled in crumbs",
                "In jedem Knödel eine ganze Pflaume, in Bröseln gewälzt");
        dish(text, "shadow_plum_cake", "Shadow Plum Cake", "Schattenpflaumenkuchen", "A slice from the tray with dark plums",
                "Ein Stück vom Blech mit dunklen Pflaumen");
        dish(text, "shadow_tea", "Shadow Tea", "Schattentee", "Drink it and fade into the shadows", "Trink ihn, und du verschwimmst mit den Schatten");
        // Feenreich: Feenmandeln und Zuckerpilze
        dish(text, "almond_crusted_fae_fish", "Almond-Crusted Fae Fish", "Feenfisch mit Mandelkruste", "Golden almonds on a rosy fish",
                "Goldene Mandeln auf rosigem Fisch");
        dish(text, "sugar_cap_omelette", "Sugar Cap Omelette", "Zuckerpilz-Omelett", "Folded around sweet pink mushrooms",
                "Um süße rosa Pilze gefaltet");
        dish(text, "fae_garden_skewer", "Fae Garden Skewer", "Feengarten-Spieß", "Sugar caps, carrot and almonds on a stick",
                "Zuckerpilze, Möhre und Mandeln am Spieß");
        dish(text, "sugar_cap_soup", "Cream of Sugar Cap Soup", "Zuckerpilz-Rahmsuppe", "Rosy cream with mushroom slices",
                "Rosiger Rahm mit Pilzscheiben");
        dish(text, "marzipan", "Marzipan", "Marzipan", "Fae almonds and sugar, in pastel colours", "Feenmandeln und Zucker, in Pastellfarben");
        dish(text, "almond_milk", "Almond Milk", "Mandelmilch", "Creamy and mild", "Cremig und mild");
        dish(text, "sugar_cap_gugelhupf", "Sugar Cap Gugelhupf", "Zuckerpilz-Gugelhupf", "A ring cake dressed like a sugar cap",
                "Ein Napfkuchen, verkleidet als Zuckerpilz");
        // Urmeer: Meersalat und Meerspargel
        dish(text, "kelp_soup", "Kelp Soup with Sea Lettuce", "Tangsuppe mit Meersalat", "Green broth with primal sea fish",
                "Grüne Brühe mit Urmeerfisch");
        dish(text, "shellfish_sea_asparagus", "Shellfish with Sea Asparagus", "Meeresfrüchte mit Meerspargel", "Fried in garlic, with crisp green stalks",
                "In Knoblauch gebraten, mit knackigen grünen Stängeln");
        dish(text, "fish_in_sea_lettuce", "Fish Wrapped in Sea Lettuce", "Fisch im Meersalatblatt", "Steamed in a green leaf", "In einem grünen Blatt gedämpft");
        dish(text, "crab_salad", "Crab Salad", "Krabbensalat", "Crab, egg and sea asparagus", "Krabbe, Ei und Meerspargel");
        dish(text, "pearl_pudding", "Pearl Pudding", "Perlenpudding", "Sweet milk pudding with sea grape pearls", "Süßer Milchpudding mit Meertraubenperlen");
        dish(text, "sea_salt_caramels", "Sea Salt Caramels", "Meersalz-Karamell", "Wrapped in wax paper, with a flake of salt",
                "In Wachspapier gewickelt, mit einer Flocke Salz");
        dish(text, "kelp_tea", "Kelp Tea", "Tangtee", "Tastes of the sea – and swims like a dolphin", "Schmeckt nach Meer – und schwimmt wie ein Delfin");
        // Abgrund: Wirrwurz und Glimmbirnen
        dish(text, "tangleroot_stew", "Tangleroot Stew", "Wirrwurz-Eintopf", "Twisted roots, mutton and chaos beans",
                "Gedrehte Wurzeln, Hammel und Chaosbohnen");
        dish(text, "root_bread", "Root Bread", "Wurzelbrot", "Dark and sweet, baked with tangleroot", "Dunkel und süß, mit Wirrwurz gebacken");
        dish(text, "pears_beans_bacon", "Pears, Beans and Bacon", "Birnen, Bohnen und Speck", "Glow pears with chaos beans and bacon",
                "Glimmbirnen mit Chaosbohnen und Speck");
        dish(text, "abyss_fish_tangleroot", "Abyss Fish on Tangleroot", "Abgrundfisch auf Wirrwurz", "Baked on a bed of twisted roots",
                "Auf einem Bett gedrehter Wurzeln gebacken");
        dish(text, "pear_helene", "Pear Belle Hélène", "Birne Helene", "A glowing pear under warm chocolate", "Eine leuchtende Birne unter warmer Schokolade");
        dish(text, "glow_pear_juice", "Glow Pear Juice", "Glimmbirnensaft", "Bright as a lantern", "Hell wie eine Laterne");
        dish(text, "tangleroot_cake", "Tangleroot Cake", "Wirrwurz-Kuchen", "Like carrot cake – with frosting and almonds",
                "Wie Rüblikuchen – mit Frischkäsecreme und Mandeln");
    }

    private static void dish(HeroLang.Text text, String id, String en, String de, String loreEn, String loreDe) {
        text.add("item.kingdomsatwar." + id, en, de);
        text.add("lore.kingdomsatwar." + id + ".1", loreEn, loreDe);
    }
}
