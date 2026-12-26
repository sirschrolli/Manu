package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Küche der Welten (seit 1.16): Speisen, Getränke, der Käselaib und die Glutschote. */
final class CuisineLang {
    private CuisineLang() {}

    private static void item(HeroLang.Text text, String id, String english, String deutsch) {
        text.add("item.kingdomsatwar." + id, english, deutsch);
    }

    private static void lore(HeroLang.Text text, String id, String english, String deutsch) {
        text.add("lore.kingdomsatwar." + id + ".1", english, deutsch);
    }

    static void register(HeroLang.Text text) {
        item(text, "flour", "Flour", "Mehl");
        // Sennhütte
        item(text, "cheese", "Cheese", "Bergkäse");
        text.add("block.kingdomsatwar.cheese_wheel", "Cheese Wheel", "Käselaib");
        lore(text, "cheese_wheel", "Place it on the table – four slices", "Auf den Tisch stellen – vier Stücke");
        item(text, "cheese_spaetzle", "Cheese Spaetzle", "Käsespätzle");
        item(text, "pretzel", "Pretzel", "Brezel");
        item(text, "raw_sausage", "Raw Sausage", "Rohe Bratwurst");
        item(text, "sausage", "Grilled Sausage", "Bratwurst");
        // Schmugglerhöhle, Galeone
        item(text, "rum", "Rum", "Rum");
        lore(text, "rum", "Tougher for a while – too much makes your head spin", "Eine Weile zäher – zu viel dreht einem den Kopf");
        // Unterwelt
        text.add("block.kingdomsatwar.ember_peppers", "Ember Peppers", "Glutschoten");
        item(text, "ember_pepper", "Ember Pepper", "Glutschote");
        lore(text, "ember_pepper", "Burning hot: briefly fire resistant. Grows on soul soil", "Brennend scharf: kurz feuerfest. Wächst auf Seelenerde");
        item(text, "ember_chili", "Ember Chili", "Glutchili");
        lore(text, "ember_chili", "Lava can't hurt you for a minute", "Eine Minute lang macht einem Lava nichts aus");
        item(text, "fungus_skewer", "Roasted Fungus Skewer", "Gerösteter Pilzspieß");
        // End
        item(text, "hardtack", "Hardtack", "Schiffszwieback");
        item(text, "chorus_jam", "Chorus Jam", "Chorusmarmelade");
        lore(text, "chorus_jam", "Sweet and light: you drift down like a feather", "Süß und leicht: man sinkt danach wie eine Feder");
        // Schattenwelt
        item(text, "dusk_porridge", "Dusk Porridge", "Dämmerbrei");
        lore(text, "dusk_porridge", "The monks' breakfast: see in the dark", "Die Morgenspeise der Mönche: sehen im Dunkeln");
        item(text, "soul_berry_pie", "Soul Berry Pie", "Seelenbeerkuchen");
        lore(text, "soul_berry_pie", "Glowing berries: see in the dark", "Leuchtende Beeren: sehen im Dunkeln");
        // Leere
        item(text, "star_candy", "Star Candy", "Sternenkandis");
        lore(text, "star_candy", "Crackles on the tongue – swift as a star", "Knistert auf der Zunge – flink wie ein Stern");
        // Abgrund
        item(text, "upside_down_cake", "Upside-Down Cake", "Sturzkuchen");
        lore(text, "upside_down_cake", "Turned out of the tin – you fall a little slower", "Gestürzt gebacken – man fällt danach langsamer");
        item(text, "pilgrim_ration", "Pilgrim's Ration", "Pilgerration");
        // Urmeer
        item(text, "fish_soup", "Fish Soup", "Fischsuppe");
        lore(text, "fish_soup", "Warms you through – hold your breath longer", "Wärmt durch – man hält länger die Luft an");
        item(text, "fish_roll", "Fish Roll", "Fischbrötchen");
        // Feenreich
        item(text, "gingerbread", "Gingerbread", "Lebkuchen");
        item(text, "fae_tea", "Fae Tea", "Feentee");
        lore(text, "fae_tea", "Moonbell tea: refreshes and heals a little", "Mondglöckchentee: belebt und heilt ein wenig");
        item(text, "glimmer_cupcake", "Glimmer Cupcake", "Glimmerküchlein");
        lore(text, "glimmer_cupcake", "Baked with fae dust – jump as if on clouds", "Mit Feenstaub gebacken – springen wie auf Wolken");

        // die Feldfrüchte der Welten (2.0)
        text.add("block.kingdomsatwar.rice", "Rice", "Reis");
        item(text, "rice", "Rice", "Reis");
        lore(text, "rice", "Plant in shallow water over dirt or mud", "In seichtes Wasser über Erde oder Schlamm pflanzen");
        item(text, "rice_pudding", "Rice Pudding", "Milchreis");
        item(text, "sushi", "Sushi", "Sushi");
        text.add("block.kingdomsatwar.sea_grape_plant", "Sea Grapes", "Meertrauben");
        item(text, "sea_grapes", "Sea Grapes", "Meertrauben");
        lore(text, "sea_grapes", "Salty and crunchy. Plant underwater on sand", "Salzig und knackig. Unter Wasser auf Sand pflanzen");
        item(text, "sea_grape_salad", "Sea Grape Salad", "Meertraubensalat");
        lore(text, "sea_grape_salad", "Breathe underwater for a minute", "Eine Minute lang Kiemen");
        text.add("block.kingdomsatwar.float_berry_bush", "Float Berry Bush", "Schwebebeerenstrauch");
        item(text, "float_berries", "Float Berries", "Schwebebeeren");
        lore(text, "float_berries", "Light as air. Plant on end stone", "Leicht wie Luft. Auf Endstein pflanzen");
        item(text, "float_berry_tart", "Float Berry Tart", "Schwebebeerentörtchen");
        lore(text, "float_berry_tart", "Jump higher and land softly", "Höher springen, sanft landen");
        text.add("block.kingdomsatwar.shadow_tubers", "Shadow Tubers", "Schattenknollen");
        item(text, "shadow_tuber", "Shadow Tuber", "Schattenknolle");
        lore(text, "shadow_tuber", "Grows even in darkness. Plant on farmland", "Wächst auch im Dunkeln. Auf Ackerland pflanzen");
        item(text, "roasted_shadow_tuber", "Roasted Shadow Tuber", "Geröstete Schattenknolle");
        item(text, "shadow_tuber_stew", "Tuber Stew", "Knolleneintopf");
        lore(text, "shadow_tuber_stew", "Makes you as tough as an Umbran", "Macht zäh wie die Umbrer");
        text.add("block.kingdomsatwar.starfruit_bush", "Starfruit Bush", "Sternfruchtstrauch");
        item(text, "starfruit", "Starfruit", "Sternfrucht");
        lore(text, "starfruit", "Glows from within. Plant on void moss or stardust", "Leuchtet von innen. Auf Leerenmoos oder Sternenstaub pflanzen");
        item(text, "starfruit_juice", "Starfruit Juice", "Sternfruchtsaft");
        lore(text, "starfruit_juice", "See in the dark – and be swift", "Sehen im Dunkeln – und flink sein");
        text.add("block.kingdomsatwar.chaos_bean_bush", "Chaos Bean Bush", "Chaosbohnenstrauch");
        item(text, "chaos_beans", "Chaos Beans", "Chaosbohnen");
        lore(text, "chaos_beans", "Every bean works differently – not always well", "Jede Bohne wirkt anders – nicht immer gut");
        item(text, "chaos_bean_stew", "Chaos Bean Stew", "Chaosbohneneintopf");
        lore(text, "chaos_bean_stew", "Different every time – but always good", "Jedes Mal anders – aber immer gut");
        text.add("block.kingdomsatwar.fae_berry_bush", "Fae Berry Bush", "Feenbeerenstrauch");
        item(text, "fae_berries", "Fae Berries", "Feenbeeren");
        lore(text, "fae_berries", "Sweet and healing. Plant on fae grass", "Süß und heilsam. Auf Feengras pflanzen");
        item(text, "fae_pancakes", "Fae Pancakes", "Feenpfannkuchen");
        lore(text, "fae_pancakes", "Heal for a while", "Heilen eine Weile");

        // Noch mehr Essen (1.0 Beta 10): je Welt zwei neue Pflanzen
        plant(text, "strawberry_bush", "Strawberry Bush", "Erdbeerstrauch", "strawberries", "Strawberries", "Erdbeeren",
                "Sweet and juicy. Plant on grass, dirt or farmland", "Süß und saftig. Auf Gras, Erde oder Acker pflanzen");
        plant(text, "mint_bush", "Mint", "Minze", "mint", "Mint", "Minze",
                "Cool and fresh. Plant on grass, dirt or farmland", "Kühl und frisch. Auf Gras, Erde oder Acker pflanzen");
        plant(text, "fire_fig_bush", "Fire Fig Bush", "Feuerfeigenstrauch", "fire_figs", "Fire Figs", "Feuerfeigen",
                "Glowing within, tasting of honey and smoke. Plant on netherrack or nylium",
                "Glühen von innen, schmecken nach Honig und Rauch. Auf Netherrack oder Nezel pflanzen");
        plant(text, "ash_leek_bush", "Ash Leek", "Aschenlauch", "ash_leek", "Ash Leek", "Aschenlauch",
                "Grey as ash, sharp as onion. Plant on soul soil, soul sand, basalt or netherrack",
                "Grau wie Asche, scharf wie Zwiebel. Auf Seelenerde, Seelensand, Basalt oder Netherrack pflanzen");
        plant(text, "star_anise_bush", "Star Anise Bush", "Sternanisstrauch", "star_anise", "Star Anise", "Sternanis",
                "A spice like a little star. Plant on void moss, stardust or end stone",
                "Ein Gewürz wie ein kleiner Stern. Auf Leerenmoos, Sternenstaub oder Endstein pflanzen");
        plant(text, "pearl_onion_bush", "Pearl Onions", "Perlzwiebeln", "pearl_onions", "Pearl Onions", "Perlzwiebeln",
                "Small and round, shimmering like ender pearls. Plant on end stone",
                "Klein und rund, schimmernd wie Enderperlen. Auf Endstein pflanzen");
        plant(text, "moon_squash_vine", "Moon Squash Vine", "Mondkürbisranke", "moon_squash", "Moon Squash", "Mondkürbis",
                "Pale as the moon, softly glowing. Plant on shadow grass or shadow soil",
                "Bleich wie der Mond, leuchtet ein wenig. Auf Schattengras oder Schattenerde pflanzen");
        plant(text, "shadow_plum_bush", "Shadow Plum Bush", "Schattenpflaumenstrauch", "shadow_plums", "Shadow Plums", "Schattenpflaumen",
                "Almost black, golden inside. Plant on shadow grass or shadow soil",
                "Fast schwarz, innen golden. Auf Schattengras oder Schattenerde pflanzen");
        plant(text, "fae_almond_bush", "Fae Almond Bush", "Feenmandelstrauch", "fae_almonds", "Fae Almonds", "Feenmandeln",
                "Sweet and tender – for marzipan. Plant on fae grass or fae soil",
                "Süß und zart – für Marzipan. Auf Feengras oder Feenerde pflanzen");
        plant(text, "sugar_cap_patch", "Sugar Caps", "Zuckerpilze", "sugar_caps", "Sugar Caps", "Zuckerpilze",
                "Pink, dotted and sweet as candy floss. Plant on fae grass or fae soil",
                "Rosa, getupft und süß wie Zuckerwatte. Auf Feengras oder Feenerde pflanzen");
        plant(text, "sea_lettuce_plant", "Sea Lettuce", "Meersalat", "sea_lettuce", "Sea Lettuce", "Meersalat",
                "Salty green leaves from the seabed. Plant underwater on sand", "Salzige grüne Blätter vom Meeresgrund. Unter Wasser auf Sand pflanzen");
        plant(text, "sea_asparagus_bush", "Sea Asparagus", "Meerspargel", "sea_asparagus", "Sea Asparagus", "Meerspargel",
                "Crisp green stalks, salted by the sea. Plant on sand or gravel",
                "Knackige grüne Stängel, vom Meer gesalzen. Auf Sand oder Kies pflanzen");
        plant(text, "tangleroot_bush", "Tangleroot", "Wirrwurz", "tangleroot", "Tangleroot", "Wirrwurz",
                "A twisted root, sweet as a carrot. Plant where the abyss grows",
                "Eine verdrehte Wurzel, süß wie eine Möhre. Dort pflanzen, wo der Abgrund wächst");
        plant(text, "glow_pear_bush", "Glow Pear Bush", "Glimmbirnenstrauch", "glow_pears", "Glow Pears", "Glimmbirnen",
                "Little lanterns in the dark of the abyss. Plant where the abyss grows",
                "Kleine Laternen im Dunkel des Abgrunds. Dort pflanzen, wo der Abgrund wächst");
    }

    /** Eine Pflanze (1.0 Beta 10): der Block, die Frucht (zugleich das Saatgut) und eine Zeile, wo sie wächst. */
    private static void plant(HeroLang.Text text, String block, String blockEn, String blockDe, String fruit, String fruitEn, String fruitDe,
            String loreEn, String loreDe) {
        text.add("block.kingdomsatwar." + block, blockEn, blockDe);
        item(text, fruit, fruitEn, fruitDe);
        lore(text, fruit, loreEn, loreDe);
    }
}
