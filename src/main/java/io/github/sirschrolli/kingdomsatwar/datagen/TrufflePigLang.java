package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Trüffelschweins (3.4.7): es selbst, sein Spawn-Ei, die Trüffel, das Trüffelragout und die Untertitel seiner Klänge. */
final class TrufflePigLang {
    private TrufflePigLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.truffle_pig", "Truffle Pig", "Trüffelschwein");
        text.add("item.kingdomsatwar.truffle_pig_spawn_egg", "Truffle Pig Spawn Egg", "Trüffelschwein-Spawn-Ei");
        text.add("item.kingdomsatwar.truffle", "Truffle", "Trüffel");
        text.add("lore.kingdomsatwar.truffle.1", "A noble ingredient – worth a good deal at the market",
                "Eine edle Zutat – auf dem Markt viel wert");
        text.add("item.kingdomsatwar.truffle_ragout", "Truffle Ragout", "Trüffelragout");
        text.add("lore.kingdomsatwar.truffle_ragout.1", "Mushrooms, potatoes and shaved truffle – a feast that heals",
                "Pilze, Kartoffeln und gehobelte Trüffel – ein Festessen, das heilt");
        text.add("subtitles.kingdomsatwar.entity.truffle_pig.sniff", "Truffle pig sniffs", "Trüffelschwein schnüffelt");
        text.add("subtitles.kingdomsatwar.entity.truffle_pig.dig", "Truffle pig roots", "Trüffelschwein wühlt");
        text.add("subtitles.kingdomsatwar.entity.truffle_pig.find", "Truffle pig squeals with joy", "Trüffelschwein quiekt vor Freude");
    }
}
