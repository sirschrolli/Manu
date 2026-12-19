package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Kobolds (3.4.2): er selbst, sein Spawn-Ei, die Meldung, wenn er einem etwas stiehlt, und die Untertitel seiner Klänge. */
final class KoboldLang {
    private KoboldLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.kobold", "Kobold", "Kobold");
        text.add("item.kingdomsatwar.kobold_spawn_egg", "Kobold Spawn Egg", "Kobold-Spawn-Ei");
        text.add("message.kingdomsatwar.kobold.stole", "A kobold snatched %s × %s from your pocket!",
                "Ein Kobold hat dir %s × %s aus der Tasche stibitzt!");
        text.add("subtitles.kingdomsatwar.entity.kobold.ambient", "Kobold whispers", "Kobold tuschelt");
        text.add("subtitles.kingdomsatwar.entity.kobold.giggle", "Kobold giggles", "Kobold kichert");
        text.add("subtitles.kingdomsatwar.entity.kobold.snatch", "Kobold snatches something", "Kobold greift zu");
        text.add("subtitles.kingdomsatwar.entity.kobold.hurt", "Kobold squeaks", "Kobold quiekt");
        text.add("subtitles.kingdomsatwar.entity.kobold.death", "Kobold dies", "Kobold stirbt");
        text.add("subtitles.kingdomsatwar.entity.kobold.step", "Bare feet patter", "Nackte Füße tappen");
        text.add("subtitles.kingdomsatwar.entity.kobold.dig", "Little pick strikes stone", "Kleine Hacke schlägt auf Stein");
    }
}
