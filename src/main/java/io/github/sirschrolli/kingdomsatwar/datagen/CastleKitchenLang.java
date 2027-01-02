package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der Burgküche (2.0): die zwölf neuen Kochtische mit ihren Minispielen, die Vorräte aus Mühle, Butterfass und Teigtisch, drei Feldfrüchte und einundvierzig
 * Gerichte und Getränke, wie sie auf einer Burg auf den Tisch kamen.
 */
final class CastleKitchenLang {
    private CastleKitchenLang() {}

    static void register(HeroLang.Text text) {
        tables(text);
        furniture(text);
        games(text);
        window(text);
        provisions(text);
        dishes(text);
    }

    // =====================================================================================
    // Die Tische
    // =====================================================================================

    private static void tables(HeroLang.Text text) {
        table(text, "grill", "grill", "Grill", "Grill", "Sausages, ribs, skewers and fish over glowing coals", "Würste, Rippchen, Spieße und Fisch über der Glut",
                "Turn each piece at the right moment", "Wende jedes Stück im richtigen Augenblick");
        table(text, "great_cauldron", "cauldron", "Great Cauldron", "Großer Kessel", "Soups and stews for the whole table", "Suppen und Eintöpfe für die ganze Tafel",
                "Friends can stir along: right-click it while someone is cooking", "Freunde können mitrühren: Rechtsklick, während jemand kocht");
        table(text, "stone_oven", "stone_oven", "Stone Oven", "Steinofen", "Loaves, pies and flatbreads, pushed in with the peel", "Brot, Pasteten und Fladen, mit dem Schieber eingeschossen",
                "Push each loaf right onto its circle", "Schieb jeden Laib genau auf seinen Kreis");
        table(text, "roasting_spit", "spit", "Roasting Spit", "Drehspieß", "Goose, lamb, haunch and a whole suckling pig", "Gans, Lamm, Keule und ein ganzes Spanferkel",
                "Keep turning until it is golden brown all round", "Drehen, bis alles ringsum goldbraun ist");
        table(text, "dough_table", "dough_table", "Dough Table", "Teigtisch", "Knead dough, shape dumplings, doughnuts and Maultaschen", "Teig kneten, Knödel, Krapfen und Maultaschen formen",
                "Roll it out right up to the line", "Bis genau an die Linie ausrollen");
        table(text, "hand_mill", "mill", "Hand Mill and Mortar", "Mühle und Mörser", "Grain becomes flour – twice as much as by hand", "Aus Korn wird Mehl – doppelt so viel wie von Hand",
                "Grinds spices that make every dish better", "Mahlt Gewürze, die jedes Gericht besser machen");
        table(text, "butter_churn", "churn", "Butter Churn and Cheese Press", "Butterfass und Käsepresse", "Milk becomes cream, butter, curd and cheese", "Aus Milch werden Rahm, Butter, Quark und Käse",
                "Churn to the beat", "Im Takt stampfen");
        table(text, "fish_table", "fish_table", "Fish Table", "Fischtisch", "Fillet fish and dress smoked fish", "Fische filetieren und Räucherfisch anrichten",
                "Follow the line with the knife", "Mit dem Messer der Linie folgen");
        table(text, "confectionery", "confectionery", "Confectioner's Table", "Zuckerbäckertisch", "Gingerbread, waffles, tarts and candied fruit", "Lebkuchen, Waffeln, Torten und kandierte Früchte",
                "Remember the pattern, then decorate", "Muster merken, dann verzieren");
        table(text, "cooling_barrel", "cooling_barrel", "Cooling Barrel", "Kühlfass", "Aspic, buttermilk and strong beer, cold as a cellar", "Sülze, Buttermilch und Starkbier, kellerkalt",
                "Layer ice and salt up to the line", "Eis und Salz bis zur Linie schichten");
        table(text, "juice_press", "juice_press", "Juice Press", "Saftpresse", "Must and juice from apples, pears and berries", "Most und Saft aus Äpfeln, Birnen und Beeren",
                "Pick out leaves, stones and rotten fruit", "Laub, Steine und Faules auslesen");
        table(text, "herb_table", "herb_table", "Herb Table", "Kräutertisch", "Tea, honey milk, spiced wine and herb beer", "Kräutertee, Honigmilch, Würzwein und Kräuterbier",
                "Pick the right herbs in the right order", "Die richtigen Kräuter der Reihe nach zupfen");
    }

    private static void table(HeroLang.Text text, String block, String key, String en, String de, String oneEn, String oneDe, String twoEn, String twoDe) {
        text.add("block.kingdomsatwar." + block, en, de);
        text.add("kitchen.kingdomsatwar.station." + key, en, de);
        text.add("lore.kingdomsatwar." + block + ".1", oneEn, oneDe);
        text.add("lore.kingdomsatwar." + block + ".2", twoEn, twoDe);
    }

    // =====================================================================================
    // Die Möbel und das Geschirr
    // =====================================================================================

    private static void furniture(HeroLang.Text text) {
        piece(text, "kitchen_counter", "Kitchen Counter", "Küchenschrank", "Lines up and turns corners – kitchen tables take ingredients from it",
                "Wird zur Zeile und läuft um die Ecke – die Kochtische nehmen Zutaten daraus");
        piece(text, "wall_cabinet", "Wall Cabinet", "Hängeschrank", "Hang it above the counter – kitchen tables take ingredients from it",
                "Über die Arbeitsplatte hängen – die Kochtische nehmen Zutaten daraus");
        piece(text, "kitchen_shelf", "Kitchen Shelf", "Küchenregal", "Six places: right-click to put something up, empty-handed to take it down",
                "Sechs Plätze: Rechtsklick stellt etwas hin, mit leerer Hand nimmt man es herunter");
        piece(text, "pot_rack", "Hanging Pots", "Hängetöpfe", "Hangs from the ceiling and rattles", "Hängt unter der Decke und klappert");
        piece(text, "kitchen_sink", "Sink", "Spüle", "Fills buckets and bottles, and gives water for the dough", "Füllt Eimer und Flaschen und gibt Wasser für den Teig");
        piece(text, "ice_chest", "Ice Chest", "Eisschrank", "Store meat and milk – kitchen tables take ingredients from it",
                "Für Fleisch und Milch – die Kochtische nehmen Zutaten daraus");
        with(text, "wooden_plate", "Wooden Plate", "Holzteller", "With spoon and knife – sneak and right-click to lay the table", "Mit Löffel und Messer – schleichen und Rechtsklick deckt den Tisch");
        with(text, "pewter_plate", "Pewter Plate", "Zinnteller", "With a golden rim, for guests – sneak and right-click to lay the table",
                "Mit Goldrand, für Gäste – schleichen und Rechtsklick deckt den Tisch");
        with(text, "candlestick", "Candlestick", "Kerzenleuchter", "Lights up the table – sneak and right-click to set it down", "Bringt Licht auf den Tisch – schleichen und Rechtsklick stellt ihn hin");
    }

    private static void piece(HeroLang.Text text, String id, String en, String de, String loreEn, String loreDe) {
        text.add("block.kingdomsatwar." + id, en, de);
        text.add("lore.kingdomsatwar." + id + ".1", loreEn, loreDe);
    }

    // =====================================================================================
    // Die Minispiele
    // =====================================================================================

    private static void games(HeroLang.Text text) {
        game(text, "grill", "Grilling", "Grillen", "Each piece cooks at its own pace. Click it when its ring is golden – first to turn it, then to take it off the fire.",
                "Jedes Stück gart nach seiner eigenen Uhr. Klick es an, wenn sein Ring golden ist – erst zum Wenden, dann herunter vom Feuer.",
                "Click: turn, take off", "Klick: wenden, abnehmen");
        game(text, "surge", "Minding the Cauldron", "Kessel hüten", "The cauldron boils up here and there. Move the paddle to each bubble before it bursts. Friends at the cauldron can help.",
                "Im Kessel wallt es auf, mal hier, mal dort. Führ das Paddel zu jeder Blase, ehe sie platzt. Freunde am Kessel können helfen.",
                "Move the mouse to the bubbles", "Mit der Maus zu den Blasen");
        game(text, "shove", "Loading the Oven", "Einschießen", "Aim left and right with the mouse, hold to gain momentum and let go: the loaf should land on its chalk circle.",
                "Ziel mit der Maus nach links und rechts, halte für Schwung und lass los: Der Laib soll auf seinem Kreidekreis landen.",
                "Hold: momentum, let go: push", "Halten: Schwung, loslassen: hinein");
        game(text, "turn", "Turning the Spit", "Spieß drehen", "Only the side facing down cooks. Hold to turn, let go to linger. The wheel shows which sides are still pale.",
                "Nur was unten ist, gart. Halte zum Drehen, lass los zum Verweilen. Das Rad zeigt, welche Seiten noch blass sind.",
                "Hold: turn", "Halten: drehen");
        game(text, "roll", "Rolling Out", "Ausrollen", "Hold and push the rolling pin from the middle outwards, all round up to the flour line – but not beyond it.",
                "Halte und schieb das Nudelholz von der Mitte nach außen, ringsum bis an die Mehllinie – aber nicht darüber.",
                "Hold: roll outwards", "Halten: nach außen rollen");
        game(text, "grind", "Grinding", "Mahlen", "Circle around the millstone with the mouse. Keep the pace in the green field – it wanders.",
                "Kreise mit der Maus um den Mühlstein. Halte das Tempo im grünen Feld – es wandert.",
                "Circle with the mouse", "Mit der Maus kreisen");
        game(text, "churn", "Churning", "Stampfen", "Click whenever a drop of cream lies right in the copper ring.",
                "Klicke immer dann, wenn ein Rahmtropfen genau im Kupferring liegt.",
                "Click: churn", "Klick: stampfen");
        game(text, "fillet", "Filleting", "Filetieren", "Start at the glowing end, hold and draw the knife along the dashed line – the closer, the better.",
                "Setz am leuchtenden Anfang an, halte und zieh das Messer die gestrichelte Linie entlang – je näher, desto besser.",
                "Hold: cut along the line", "Halten: der Linie nach");
        game(text, "decorate", "Decorating", "Verzieren", "Watch where cherries, almonds and honey stars light up – then set them in the same order.",
                "Merk dir, wo Kirschen, Mandeln und Honigsterne aufleuchten – dann setz sie in derselben Reihenfolge.",
                "Click: same order", "Klick: gleiche Reihenfolge");
        text.add("kitchen.kingdomsatwar.hint.decorate.watch", "Watch closely", "Genau hinsehen");
        game(text, "layer", "Layering Ice and Salt", "Eis und Salz schichten", "Hold to pour, let go at the golden line – first ice, then salt, then ice again.",
                "Halte zum Schütten, lass an der goldenen Linie los – erst Eis, dann Salz, dann wieder Eis.",
                "Hold: pour", "Halten: schütten");
        text.add("kitchen.kingdomsatwar.hint.layer.ice", "Hold: pour ice", "Halten: Eis schütten");
        text.add("kitchen.kingdomsatwar.hint.layer.salt", "Hold: pour salt", "Halten: Salz schütten");
        game(text, "sort", "Sorting Fruit", "Auslesen", "Click away leaves, twigs, stones and rotten apples before they drop into the press. Let good fruit roll.",
                "Klick Laub, Zweige, Steine und faule Äpfel weg, ehe sie in die Presse fallen. Gutes Obst lass rollen.",
                "Click: pick it out", "Klick: aussortieren");
        game(text, "herbs", "Picking Herbs", "Kräuter zupfen", "The note shows what goes into the kettle next. Click the right bundle quickly – every wrong one costs you.",
                "Auf dem Zettel steht, was als Nächstes in den Kessel soll. Klick schnell den richtigen Bund – jeder Fehlgriff kostet.",
                "Click: pick", "Klick: zupfen");
        text.add("kitchen.kingdomsatwar.word.perfect", "Perfect!", "Perfekt!");
        text.add("kitchen.kingdomsatwar.word.good", "Good", "Gut");
        text.add("kitchen.kingdomsatwar.word.close", "Close", "Knapp");
        text.add("kitchen.kingdomsatwar.word.miss", "Missed", "Daneben");
        text.add("kitchen.kingdomsatwar.surge.help", "%s is stirring along!", "%s rührt mit!");
        text.add("kitchen.kingdomsatwar.turn.done", "Golden brown all round!", "Ringsum goldbraun!");
        text.add("kitchen.kingdomsatwar.grind.right", "Fine flour", "Fein gemahlen");
        text.add("kitchen.kingdomsatwar.grind.slow", "Too slow", "Zu langsam");
        text.add("kitchen.kingdomsatwar.grind.fast", "Too fast", "Zu schnell");
        text.add("kitchen.kingdomsatwar.sort.caught", "Caught!", "Erwischt!");
        text.add("kitchen.kingdomsatwar.sort.spoiled", "That got in!", "Das ist hineingefallen!");
        text.add("kitchen.kingdomsatwar.sort.good", "That was good fruit", "Das war gutes Obst");
        text.add("kitchen.kingdomsatwar.herbs.wrong", "Wrong herb", "Falsches Kraut");
        text.add("kitchen.kingdomsatwar.decorate.watch", "Remember the order!", "Merk dir die Reihenfolge!");
    }

    private static void game(HeroLang.Text text, String key, String en, String de, String howEn, String howDe, String hintEn, String hintDe) {
        text.add("kitchen.kingdomsatwar.game." + key, en, de);
        text.add("kitchen.kingdomsatwar.how." + key, howEn, howDe);
        text.add("kitchen.kingdomsatwar.hint." + key, hintEn, hintDe);
    }

    private static void window(HeroLang.Text text) {
        text.add("kitchen.kingdomsatwar.spice.add", "Add spice: +%s points, uses one", "Würzen: +%s Punkte, verbraucht eins");
        text.add("kitchen.kingdomsatwar.spice.none", "With spice from the mill: +%s points", "Mit Gewürz aus der Mühle: +%s Punkte");
        text.add("kitchen.kingdomsatwar.stored", "%s of it in the cupboards here", "%s davon in den Schränken hier");
        text.add("kitchen.kingdomsatwar.stir.more", "Stir on – it gets better", "Rühr weiter – es wird besser");
        text.add("kitchen.kingdomsatwar.stir.enough", "Well stirred!", "Gut gerührt!");
        text.add("kitchen.kingdomsatwar.stir.shared", "You stirred along – here is your share: %s", "Mitgerührt – hier ist dein Anteil: %s");
    }

    // =====================================================================================
    // Vorräte und Felder
    // =====================================================================================

    private static void provisions(HeroLang.Text text) {
        text.add("item.kingdomsatwar.cream", "Cream", "Rahm");
        text.add("item.kingdomsatwar.butter", "Butter", "Butter");
        text.add("item.kingdomsatwar.curd", "Curd", "Quark");
        text.add("item.kingdomsatwar.lard", "Lard", "Schmalz");
        text.add("item.kingdomsatwar.dough", "Dough", "Teig");
        text.add("item.kingdomsatwar.raw_goose", "Raw Goose", "Rohe Gans");
        with(text, "castle_spice", "Castle Spice", "Burggewürz", "Makes any savoury dish better – choose it in the cookbook", "Macht jedes herzhafte Gericht besser – im Kochbuch dazuwählen");
        with(text, "gingerbread_spice", "Gingerbread Spice", "Lebkuchengewürz", "Makes sweets and drinks better – choose it in the cookbook", "Macht Süßes und Getränke besser – im Kochbuch dazuwählen");
        with(text, "wooden_mug", "Wooden Mug", "Holzkrug", "For must, beer and milk – you keep it after drinking", "Für Most, Bier und Milch – bleibt nach dem Trinken");
        with(text, "pewter_goblet", "Pewter Goblet", "Zinnkelch", "For spiced wine and herb tea – you keep it after drinking", "Für Würzwein und Kräutertee – bleibt nach dem Trinken");
        text.add("item.kingdomsatwar.peas", "Peas", "Erbsen");
        text.add("item.kingdomsatwar.lentils", "Lentils", "Linsen");
        text.add("item.kingdomsatwar.millet", "Millet", "Hirse");
        text.add("block.kingdomsatwar.pea_plant", "Pea Plant", "Erbsenpflanze");
        text.add("block.kingdomsatwar.lentil_plant", "Lentil Plant", "Linsenpflanze");
        text.add("block.kingdomsatwar.millet_plant", "Millet Plant", "Hirsepflanze");
    }

    // =====================================================================================
    // Gerichte und Getränke
    // =====================================================================================

    private static void dishes(HeroLang.Text text) {
        // vom Feuer
        with(text, "sausage_roll", "Sausage in Bread", "Bratwurst im Brot", "Straight from the grate, as at every market", "Frisch vom Rost, wie auf jedem Markt");
        with(text, "spare_ribs", "Honey Ribs", "Rippchen", "Glazed with honey, eaten with the fingers", "Mit Honig bestrichen, mit den Fingern gegessen");
        with(text, "stick_fish", "Fish on a Stick", "Fisch am Stock", "Grilled over the coals, with nothing but salt", "Über der Glut gegart, nur mit Salz");
        with(text, "knights_skewer", "Knight's Skewer", "Ritterspieß", "Beef, onion and tomato on a long skewer", "Rind, Zwiebel und Tomate am langen Spieß");
        with(text, "venison_steak", "Venison Steak", "Hirschsteak", "Pink inside, with melting butter", "Innen rosa, mit zerlaufener Butter");
        with(text, "spit_lamb", "Spit-Roasted Lamb", "Lamm vom Spieß", "Garlic and mint under a crisp skin", "Knoblauch und Minze unter knuspriger Haut");
        with(text, "roast_goose", "Roast Goose", "Gänsebraten", "Stuffed with apples, the pride of every feast", "Mit Äpfeln gefüllt, der Stolz jeder Tafel");
        with(text, "venison_haunch", "Haunch of Venison", "Hirschkeule", "Turned slowly and basted with wine", "Langsam gedreht und mit Wein begossen");
        with(text, "suckling_pig", "Suckling Pig", "Spanferkel", "A whole piglet with an apple in its mouth", "Ein ganzes Ferkel mit einem Apfel im Maul");
        // aus Kessel und Topf
        with(text, "pea_soup", "Pea Soup with Bacon", "Erbsensuppe mit Speck", "So thick that the spoon stands up", "So dick, dass der Löffel steht");
        with(text, "lentil_stew", "Lentil Stew", "Linseneintopf", "Keeps a mason going until evening", "Hält den Maurer bis zum Abend auf den Beinen");
        with(text, "millet_porridge", "Millet Porridge", "Hirsebrei", "Warm and sweet, with a spoonful of honey", "Warm und süß, mit einem Löffel Honig");
        with(text, "beer_soup", "Beer Soup", "Biersuppe", "The breakfast of monks and millers", "Das Frühstück der Mönche und Müller");
        with(text, "knights_stew", "Knight's Stew", "Rittertopf", "Three kinds of meat and barley from one cauldron", "Dreierlei Fleisch und Gerste aus einem Kessel");
        with(text, "sauerbraten", "Sauerbraten with Dumplings", "Sauerbraten mit Knödeln", "Steeped in vinegar, in a dark sauce", "In Essig eingelegt, in dunkler Soße");
        with(text, "potato_pancakes", "Potato Pancakes", "Kartoffelpuffer", "Crisp at the edges, soft inside", "Am Rand knusprig, innen weich");
        with(text, "poor_knights", "Poor Knights", "Arme Ritter", "Old bread in egg and milk, fried golden", "Altes Brot in Ei und Milch, goldgelb gebraten");
        // Pasteten, Brot und Teig
        with(text, "rye_loaf", "Rye Loaf", "Roggenlaib", "Dark crust, still good a week later", "Dunkle Kruste, nach einer Woche noch gut");
        with(text, "cheese_flatbread", "Cheese Flatbread", "Käsefladen", "Bubbling cheese on thin dough", "Käse, der auf dünnem Teig Blasen wirft");
        with(text, "braided_loaf", "Braided Loaf", "Hefezopf", "Plaited from three strands and glazed with egg", "Aus drei Strängen geflochten, mit Ei bestrichen");
        with(text, "game_pie", "Game Pie", "Wildpastete", "Venison in a crust fit for a lord's table", "Hirsch in einer Kruste für die Tafel des Burgherrn");
        with(text, "bread_dumplings", "Bread Dumplings", "Semmelknödel", "They soak up every drop of sauce", "Sie saugen jeden Tropfen Soße auf");
        with(text, "maultaschen", "Maultaschen", "Maultaschen", "The filling hides in the dough", "Die Füllung versteckt sich im Teig");
        with(text, "lard_bread", "Bread and Lard", "Schmalzbrot", "With onions and a pinch of salt", "Mit Zwiebeln und einer Prise Salz");
        with(text, "smoked_fish_board", "Smoked Fish Board", "Räucherfischbrett", "Golden fish with curd and bread, for everyone", "Goldener Fisch mit Quark und Brot, für alle");
        with(text, "aspic", "Aspic", "Sülze", "Clear as glass and cold from the barrel", "Klar wie Glas und kalt aus dem Fass");
        // Süßes
        with(text, "honey_waffles", "Honey Waffles", "Honigwaffeln", "From the hot iron, dripping with honey", "Aus dem heißen Eisen, triefend vor Honig");
        with(text, "candied_fruit", "Candied Fruit", "Kandierte Früchte", "Shines like gemstones", "Glänzen wie Edelsteine");
        with(text, "krapfen", "Doughnuts", "Krapfen", "Fried in lard, filled with berries", "In Schmalz gebacken, mit Beeren gefüllt");
        with(text, "baked_apple", "Baked Apple", "Bratapfel", "Smells of winter evenings", "Duftet nach Winterabend");
        with(text, "almond_tart", "Almond Tart", "Mandeltorte", "Fae almonds under a sugar crust, for the whole table", "Feenmandeln unter einer Zuckerkruste, für die ganze Tafel");
        // aus Holzkrug und Zinnkelch
        with(text, "apple_must", "Apple Must", "Apfelmost", "Cloudy and sweet, straight from the press", "Trüb und süß, frisch aus der Presse");
        with(text, "berry_juice", "Berry Juice", "Beerensaft", "Dyes your tongue red", "Färbt die Zunge rot");
        with(text, "pear_must", "Pear Must", "Birnenmost", "Glows softly in the mug", "Schimmert sanft im Krug");
        with(text, "buttermilk", "Buttermilk", "Buttermilch", "What the butter leaves behind", "Was die Butter übrig lässt");
        with(text, "honey_milk", "Honey Milk", "Honigmilch", "Warm, before going to bed", "Warm, vor dem Schlafengehen");
        with(text, "herb_beer", "Herb Beer", "Kräuterbier", "Brewed with mint instead of hops", "Mit Minze statt Hopfen gewürzt");
        with(text, "strong_beer", "Strong Beer", "Starkbier", "Two mugs, and the ground begins to sway", "Zwei Krüge, und der Boden schwankt");
        with(text, "herb_tea", "Herb Tea", "Kräutertee", "Mint, daisies and honey", "Minze, Margeriten und Honig");
        with(text, "spiced_wine", "Spiced Wine", "Würzwein", "Hot, with honey and the finest spices", "Heiß, mit Honig und den feinsten Gewürzen");
        with(text, "elder_wine", "Elder Wine", "Holunderwein", "Dark berries and lilac blossoms", "Dunkle Beeren und Fliederblüten");
    }

    /** Ein Gegenstand mit einer Zeile Beschreibung. */
    private static void with(HeroLang.Text text, String id, String en, String de, String loreEn, String loreDe) {
        text.add("item.kingdomsatwar." + id, en, de);
        text.add("lore.kingdomsatwar." + id + ".1", loreEn, loreDe);
    }
}
