package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Handels (2.3): der Marktstand und sein Fenster. */
final class TradeLang {
    private TradeLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.market_stall", "Market Stall", "Marktstand");
        text.add("lore.kingdomsatwar.market_stall.1", "Villagers and citizens buy from its display", "Dorfbewohner und Bürger kaufen aus der Auslage");
        text.add("lore.kingdomsatwar.market_stall.2", "By day, when people are about – at market prices",
                "Am Tag, wenn Leute in der Nähe sind – zum Marktpreis");
        text.add("lore.kingdomsatwar.market_stall.3", "Dye the awning with any dye", "Mit Farbstoff färbt man die Markise");
        text.add("gui.kingdomsatwar.market_stall.till", "Till", "Kasse");
        text.add("gui.kingdomsatwar.market_stall.open", "Open · %s people about", "Geöffnet · %s Leute da");
        text.add("gui.kingdomsatwar.market_stall.coming", "A customer is coming", "Ein Kunde kommt");
        text.add("gui.kingdomsatwar.market_stall.next", "Next customer in ~%s s", "Nächster Kunde in ~%s s");
        text.add("gui.kingdomsatwar.market_stall.closed", "Closed for the night", "Nachts geschlossen");
        text.add("gui.kingdomsatwar.market_stall.closed.hint", "Opens in the morning", "Öffnet am Morgen");
        text.add("gui.kingdomsatwar.market_stall.no_customers", "No customers about", "Keine Kundschaft da");
        text.add("gui.kingdomsatwar.market_stall.no_customers.hint", "Set it up in a village", "Stell ihn ins Dorf");
        text.add("gui.kingdomsatwar.market_stall.empty", "The display is empty", "Die Auslage ist leer");
        text.add("gui.kingdomsatwar.market_stall.empty.hint", "Lay out market goods", "Leg Marktwaren aus");
        text.add("gui.kingdomsatwar.market_stall.today", "Today: %s lots sold", "Heute: %s Posten");
        text.add("gui.kingdomsatwar.market_stall.earned", "Takings:", "Erlös:");
        text.add("gui.kingdomsatwar.market_stall.price", "Market price: %s for %s", "Marktpreis: %s Stück für %s");
        text.add("gui.kingdomsatwar.market_stall.unsellable", "Not wanted at the market", "Nimmt der Markt nicht");
        text.add("message.kingdomsatwar.market_stall.foreign", "This stall belongs to %s.", "Dieser Stand gehört %s.");
    }
}
