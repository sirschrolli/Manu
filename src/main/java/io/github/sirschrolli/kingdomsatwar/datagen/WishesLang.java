package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu den Wünschen aus dem Test der 1.0 Beta 11: der Todeszähler, die Rezeptkarten der Küche. */
final class WishesLang {
    private WishesLang() {}

    static void register(HeroLang.Text text) {
        // der Todeszähler: bei jedem Tod für alle im Chat (in der Spielerliste steht nur „☠ 3“)
        text.add("message.kingdomsatwar.death_counter", "☠ %s – death no. %s", "☠ %s – Tod Nr. %s");

        // die Rezeptkarten: kaufen oder finden, lesen – dann kann es jeder auf der Welt kochen
        text.add("item.kingdomsatwar.recipe_card", "Recipe Card", "Rezeptkarte");
        text.add("item.kingdomsatwar.recipe_card.named", "Recipe: %s", "Rezept: %s");
        text.add("item.kingdomsatwar.recipe_card.where", "%s · %s", "%s · %s");
        text.add("item.kingdomsatwar.recipe_card.hint", "Right-click: learn it – then everyone here can cook it",
                "Rechtsklick: lernen – dann kann es hier jeder kochen");
        text.add("message.kingdomsatwar.recipe.learned", "%s learned a recipe: %s – now everyone can cook it.",
                "%s hat ein Rezept gelernt: %s – jetzt kann es jeder kochen.");
        text.add("message.kingdomsatwar.recipe.known", "You can already cook %s.", "%s könnt ihr schon kochen.");
        text.add("kitchen.kingdomsatwar.unknown", "You don't know this recipe yet – recipe cards come from innkeepers, traders and chests.",
                "Dieses Rezept kennt ihr noch nicht – Rezeptkarten gibt es beim Wirt, bei Händlern und in Truhen.");
        text.add("kitchen.kingdomsatwar.recipe_missing", "Recipe missing – innkeeper, traders, chests",
                "Rezept fehlt – beim Wirt, bei Händlern, in Truhen");
    }
}
