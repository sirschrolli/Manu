package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Waldbrands (3.7.4): der Hitzetag, das Hitzegewitter, der Brand, Waldfeuer, Brandboden und Weidenröschen, der Befehl. */
final class WildfireLang {
    private WildfireLang() {}

    static void register(HeroLang.Text text) {
        text.add("message.kingdomsatwar.wildfire.heat", "The air is hot and dry – this afternoon a heat storm threatens the forests",
                "Die Luft ist heiß und trocken – am Nachmittag droht den Wäldern ein Hitzegewitter");
        text.add("message.kingdomsatwar.wildfire.storm", "Thunder rolls from a cloudless sky …", "Donner grollt aus wolkenlosem Himmel …");
        text.add("message.kingdomsatwar.wildfire.fire", "Lightning has set the forest on fire!", "Ein Blitz hat den Wald entzündet!");
        text.add("block.kingdomsatwar.wildfire", "Wildfire", "Waldfeuer");
        text.add("block.kingdomsatwar.burnt_soil", "Burnt Soil", "Brandboden");
        text.add("block.kingdomsatwar.fireweed", "Fireweed", "Weidenröschen");
        text.add("block.kingdomsatwar.potted_fireweed", "Potted Fireweed", "Weidenröschen im Topf");
        text.add("command.kingdomsatwar.wildfire.storm", "A heat storm breaks out – lightning strikes the forests",
                "Ein Hitzegewitter zieht auf – Blitze fahren in die Wälder");
        text.add("command.kingdomsatwar.wildfire.strike", "Lightning strikes the tree at %s %s %s", "Der Blitz fährt in den Baum bei %s %s %s");
        text.add("command.kingdomsatwar.wildfire.none", "No tree nearby (forests near buildings are spared)",
                "Kein Baum in der Nähe (Wälder bei Gebautem bleiben verschont)");
    }
}
