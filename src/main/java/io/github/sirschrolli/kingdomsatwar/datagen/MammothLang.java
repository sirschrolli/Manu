package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Mammuts (3.4.4): es selbst, sein Spawn-Ei und die Untertitel seiner Klänge. */
final class MammothLang {
    private MammothLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.mammoth", "Mammoth", "Mammut");
        text.add("item.kingdomsatwar.mammoth_spawn_egg", "Mammoth Spawn Egg", "Mammut-Spawn-Ei");
        text.add("subtitles.kingdomsatwar.entity.mammoth.ambient", "Mammoth rumbles", "Mammut grollt");
        text.add("subtitles.kingdomsatwar.entity.mammoth.trumpet", "Mammoth trumpets", "Mammut trompetet");
        text.add("subtitles.kingdomsatwar.entity.mammoth.hurt", "Mammoth hurts", "Mammut wird verletzt");
        text.add("subtitles.kingdomsatwar.entity.mammoth.death", "Mammoth dies", "Mammut stirbt");
        text.add("subtitles.kingdomsatwar.entity.mammoth.step", "Ground trembles", "Boden bebt");
        text.add("subtitles.kingdomsatwar.entity.mammoth.stomp", "Mammoth stomps", "Mammut stampft");
        text.add("subtitles.kingdomsatwar.entity.mammoth.eat", "Mammoth eats", "Mammut frisst");
    }
}
