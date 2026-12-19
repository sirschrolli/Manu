package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Dorffeste (seit 2.4.3). */
final class FestivalLang {
    private FestivalLang() {}

    static void register(HeroLang.Text text) {
        text.add("festival.kingdomsatwar.may", "May Day Festival", "Maifest");
        text.add("festival.kingdomsatwar.midsummer", "Midsummer Festival", "Sonnwendfest");
        text.add("festival.kingdomsatwar.harvest", "Harvest Festival", "Erntedankfest");
        text.add("festival.kingdomsatwar.lights", "Festival of Lights", "Lichterfest");
        text.add("entity.kingdomsatwar.festival", "Festival Square", "Festplatz");
        text.add("title.kingdomsatwar.festival.in", "in %s", "in %s");
        text.add("title.kingdomsatwar.festival.village", "The village is celebrating!", "Das Dorf feiert!");
        text.add("message.kingdomsatwar.festival.today", "Today is the %s – the villages are celebrating!",
                "Heute ist %s – in den Dörfern wird gefeiert!");
        text.add("item.kingdomsatwar.may_punch", "May Punch", "Maibowle");
        text.add("item.kingdomsatwar.stick_bread", "Stick Bread", "Stockbrot");
        text.add("item.kingdomsatwar.candy_apple", "Candy Apple", "Liebesapfel");
        text.add("item.kingdomsatwar.candied_almonds", "Candied Almonds", "Gebrannte Mandeln");
        text.add("lore.kingdomsatwar.may_punch.1", "Woodruff, strawberries and cider – from the May Day Festival",
                "Waldmeister, Erdbeeren und Most – vom Maifest");
        text.add("lore.kingdomsatwar.stick_bread.1", "Baked over the Midsummer fire", "Über dem Sonnwendfeuer gebacken");
        text.add("lore.kingdomsatwar.candy_apple.1", "From the Harvest Festival – it brings luck", "Vom Erntedankfest – er bringt Glück");
        text.add("lore.kingdomsatwar.candied_almonds.1", "Warm and sweet, from the Festival of Lights", "Warm und süß, vom Lichterfest");
        text.add("command.kingdomsatwar.festival.today", "Today is the %s.", "Heute ist %s.");
        text.add("command.kingdomsatwar.festival.next", "The next festival: the %s, in %s days.", "Das nächste Fest: %s, in %s Tagen.");
        text.add("command.kingdomsatwar.festival.tomorrow", "The next festival: the %s, tomorrow.", "Das nächste Fest: %s, morgen.");
        text.add("command.kingdomsatwar.festival.on", "The villages are celebrating today: %s.", "Heute feiern die Dörfer: %s.");
        text.add("command.kingdomsatwar.festival.off", "The festival you called is over.", "Das herbeigerufene Fest ist vorbei.");
        text.add("command.kingdomsatwar.festival.set", "It is the morning of the festival day: %s.", "Es ist der Morgen des Festtags: %s.");
    }
}
