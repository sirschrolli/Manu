package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Handels (2.3): der Marktstand und sein Fenster; seit 2.3.1 der Kartentisch und die Handelskarawane. */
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
        mapTable(text);
    }

    /** Der Kartentisch und die Handelskarawane (2.3.1). */
    private static void mapTable(HeroLang.Text text) {
        text.add("block.kingdomsatwar.map_table", "Map Table", "Kartentisch");
        text.add("lore.kingdomsatwar.map_table.1", "Shows the land 2048 blocks wide, with every village", "Zeigt das Land 2048 Blöcke weit, mit allen Dörfern");
        text.add("lore.kingdomsatwar.map_table.2", "Sends trade caravans to other villages", "Schickt Handelskarawanen in andere Dörfer");
        text.add("lore.kingdomsatwar.map_table.3", "Far villages pay more – but bandits lurk", "Ferne Dörfer zahlen mehr – doch Banditen lauern");
        text.add("entity.kingdomsatwar.caravan_leader", "Caravan Leader", "Karawanenführer");
        // die Warengruppen
        text.add("trade.kingdomsatwar.category.grain", "Grain", "Getreide");
        text.add("trade.kingdomsatwar.category.produce", "Fruit and vegetables", "Obst und Gemüse");
        text.add("trade.kingdomsatwar.category.meat", "Meat", "Fleisch");
        text.add("trade.kingdomsatwar.category.fish", "Fish", "Fisch");
        text.add("trade.kingdomsatwar.category.drink", "Drinks", "Getränke");
        text.add("trade.kingdomsatwar.category.cloth", "Cloth and hides", "Tuch und Leder");
        text.add("trade.kingdomsatwar.category.building", "Building materials", "Baustoffe");
        text.add("trade.kingdomsatwar.category.pantry", "Provisions", "Vorräte");
        // das Fenster
        text.add("gui.kingdomsatwar.map_table.cargo", "Cargo", "Ladung");
        text.add("gui.kingdomsatwar.map_table.dispatch", "Set out", "Aufbruch");
        text.add("gui.kingdomsatwar.map_table.escort", "Escort", "Geleit");
        text.add("gui.kingdomsatwar.map_table.escort.tip", "Escort: mercenaries guard the caravan for %1$s. Risk of a raid only %3$s instead of %2$s.",
                "Geleitschutz: Söldner begleiten die Karawane für %1$s. Überfallgefahr nur %3$s statt %2$s.");
        text.add("gui.kingdomsatwar.map_table.escort.tip.general", "Escort: mercenaries guard the caravan – far fewer raids, but it costs extra.",
                "Geleitschutz: Söldner begleiten die Karawane – viel seltener Überfälle, kostet aber extra.");
        text.add("gui.kingdomsatwar.map_table.blocked.away", "The caravan is still on the road", "Die Karawane ist noch unterwegs");
        text.add("gui.kingdomsatwar.map_table.blocked.target", "Choose a village on the map first", "Wähle erst ein Dorf auf der Karte");
        text.add("gui.kingdomsatwar.map_table.blocked.cargo", "Load market goods first", "Lade erst Marktwaren auf");
        text.add("gui.kingdomsatwar.map_table.blocked.money", "Not enough money for the provisions (%s)", "Zu wenig Geld für den Proviant (%s)");
        text.add("gui.kingdomsatwar.map_table.drawing", "Drawing the map …", "Die Karte wird gezeichnet …");
        text.add("gui.kingdomsatwar.map_table.scale", "256 blocks", "256 Blöcke");
        text.add("gui.kingdomsatwar.map_table.outbound", "On the road", "Unterwegs");
        text.add("gui.kingdomsatwar.map_table.outbound.place", "to %s", "nach %s");
        text.add("gui.kingdomsatwar.map_table.market", "At the market", "Auf dem Markt");
        text.add("gui.kingdomsatwar.map_table.market.place", "in %s", "in %s");
        text.add("gui.kingdomsatwar.map_table.homebound", "Homeward", "Heimweg");
        text.add("gui.kingdomsatwar.map_table.homebound.place", "from %s", "aus %s");
        text.add("gui.kingdomsatwar.map_table.arriving", "Almost here!", "Gleich da!");
        text.add("gui.kingdomsatwar.map_table.arriving.place", "back from %s", "zurück aus %s");
        text.add("gui.kingdomsatwar.map_table.arriving.soon", "Coming into sight", "Kommt gerade in Sicht");
        text.add("gui.kingdomsatwar.map_table.left", "%s to go", "noch %s");
        text.add("gui.kingdomsatwar.map_table.goods", "Goods worth", "Waren wert");
        text.add("gui.kingdomsatwar.map_table.with_escort", "with escort", "mit Geleitschutz");
        text.add("gui.kingdomsatwar.map_table.without_escort", "without escort", "ohne Geleitschutz");
        text.add("gui.kingdomsatwar.map_table.distance", "%s blocks · %s min", "%s Blöcke · %s Min.");
        text.add("gui.kingdomsatwar.map_table.wants", "Wants:", "Sucht:");
        text.add("gui.kingdomsatwar.map_table.wants.tip", "Wants right now: %s", "Sucht gerade: %s");
        text.add("gui.kingdomsatwar.map_table.wants.bonus", "Pays %s %% more for it (changes every three days)",
                "Zahlt dafür %s %% mehr (wechselt alle drei Tage)");
        text.add("gui.kingdomsatwar.map_table.wanted_here", "Wanted in %s: +%s %%", "Gesucht in %s: +%s %%");
        text.add("gui.kingdomsatwar.map_table.estimate", "Revenue ≈", "Erlös ≈");
        text.add("gui.kingdomsatwar.map_table.estimate.none", "load goods", "Waren laden");
        text.add("gui.kingdomsatwar.map_table.cost", "Cost", "Kosten");
        text.add("gui.kingdomsatwar.map_table.risk", "Risk of a raid: %s", "Überfallgefahr: %s");
        text.add("gui.kingdomsatwar.map_table.trade", "Trade journey", "Handelsfahrt");
        text.add("gui.kingdomsatwar.map_table.hint.1", "Choose a village", "Wähle ein Dorf");
        text.add("gui.kingdomsatwar.map_table.hint.2", "on the map and", "auf der Karte und");
        text.add("gui.kingdomsatwar.map_table.hint.3", "load market goods", "lade Marktwaren");
        text.add("gui.kingdomsatwar.map_table.hint.4", "into the crate.", "in die Kiste.");
        text.add("gui.kingdomsatwar.map_table.no_villages.1", "No village in reach", "Kein Dorf in Reichweite");
        text.add("gui.kingdomsatwar.map_table.no_villages.2", "(150 to 1100 blocks)", "(150 bis 1100 Blöcke)");
        text.add("gui.kingdomsatwar.map_table.last", "Last journey:", "Letzte Fahrt:");
        text.add("gui.kingdomsatwar.map_table.last.robbed", "Raided! Only:", "Überfallen! Nur:");
        text.add("gui.kingdomsatwar.map_table.till", "Till", "Kasse");
        text.add("gui.kingdomsatwar.map_table.till.hint", "The caravan's takings land here", "Hier landet der Erlös der Karawane");
        text.add("gui.kingdomsatwar.map_table.too_close", "Too close for a caravan (under 150 blocks)", "Zu nah für eine Karawane (unter 150 Blöcken)");
        text.add("gui.kingdomsatwar.map_table.too_far", "Too far for a caravan (over 1100 blocks)", "Zu weit für eine Karawane (über 1100 Blöcke)");
        text.add("gui.kingdomsatwar.map_table.click", "Click to choose", "Klicken zum Auswählen");
        // Meldungen
        text.add("message.kingdomsatwar.map_table.foreign", "This map table belongs to %s.", "Dieser Kartentisch gehört %s.");
        text.add("message.kingdomsatwar.map_table.away", "The caravan is still on the road.", "Die Karawane ist noch unterwegs.");
        text.add("message.kingdomsatwar.map_table.no_target", "Choose a village on the map first.", "Wähle erst ein Dorf auf der Karte.");
        text.add("message.kingdomsatwar.map_table.no_cargo", "Load market goods first.", "Lade erst Marktwaren auf.");
        text.add("message.kingdomsatwar.map_table.no_money", "Not enough money for the provisions: %s.", "Zu wenig Geld für den Proviant: %s.");
        text.add("message.kingdomsatwar.map_table.departed", "The caravan sets out for %s – back in about %s minutes.",
                "Die Karawane bricht nach %s auf – zurück in etwa %s Minuten.");
        text.add("message.kingdomsatwar.map_table.returned", "The caravan is back from %s: %s in the till.",
                "Die Karawane ist zurück aus %s: %s in der Kasse.");
        text.add("message.kingdomsatwar.map_table.robbed", "Bandits raided the caravan on its way from %s! It brings home only %s.",
                "Banditen haben die Karawane auf dem Weg aus %s überfallen! Sie bringt nur %s heim.");
        text.add("message.kingdomsatwar.map_table.anchored", "The caravan is on the road – the table stays until it is back.",
                "Die Karawane ist unterwegs – bis sie zurück ist, bleibt der Tisch stehen.");
    }
}
