package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Geheimgänge (3.2.3): Drehregal, Geheimsteine, Stufenstein, die drei verborgenen Schalter. */
final class SecretLang {
    private SecretLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.secret_shelf", "Revolving Bookshelf", "Drehregal");
        text.add("lore.kingdomsatwar.secret_shelf.1", "Looks like any bookshelf", "Sieht aus wie jedes Bücherregal");
        text.add("lore.kingdomsatwar.secret_shelf.2", "Only a hidden switch or redstone turns it aside",
                "Nur ein verborgener Schalter oder Redstone dreht es zur Seite");
        text.add("block.kingdomsatwar.secret_stone_bricks", "Secret Stone Bricks", "Geheime Steinziegel");
        text.add("block.kingdomsatwar.secret_mossy_stone_bricks", "Secret Mossy Stone Bricks", "Geheime bemooste Steinziegel");
        text.add("block.kingdomsatwar.secret_deepslate_bricks", "Secret Deepslate Bricks", "Geheime Tiefenschieferziegel");
        text.add("block.kingdomsatwar.secret_bricks", "Secret Bricks", "Geheime Ziegelsteine");
        text.add("lore.kingdomsatwar.secret_stone.1", "Looks like the masonry around it", "Sieht aus wie das Mauerwerk ringsum");
        text.add("lore.kingdomsatwar.secret_stone.2", "Touching ones slide away together", "Aneinanderstoßende gleiten gemeinsam fort");
        text.add("block.kingdomsatwar.step_stone", "Step Stone", "Stufenstein");
        text.add("lore.kingdomsatwar.step_stone.1", "Pushes a step out of the wall", "Schiebt eine Stufe aus der Wand");
        text.add("lore.kingdomsatwar.step_stone.2", "Set diagonally, they form a staircase", "Schräg übereinander bilden sie eine Treppe");
        text.add("block.kingdomsatwar.secret_step", "Hidden Step", "Verborgene Stufe");
        text.add("block.kingdomsatwar.candle_sconce", "Candle Sconce", "Kerzenleuchter");
        text.add("block.kingdomsatwar.torch_sconce", "Torch Sconce", "Fackelhalter");
        text.add("block.kingdomsatwar.loose_book", "Bookshelf with a Loose Book", "Bücherregal mit lockerem Buch");
        text.add("lore.kingdomsatwar.secret_switch.1", "A hidden switch: pull it", "Ein verborgener Schalter: daran ziehen");
        text.add("lore.kingdomsatwar.secret_switch.2", "Moves every secret mechanism within six blocks",
                "Bewegt jeden geheimen Mechanismus im Umkreis von sechs Blöcken");
    }
}
