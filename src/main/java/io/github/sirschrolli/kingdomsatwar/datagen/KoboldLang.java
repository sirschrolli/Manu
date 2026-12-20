package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte des Kobolds (3.4.2): er selbst, sein Spawn-Ei, der Tod durch sein Zwicken und die Untertitel seiner Klänge. Meldungen gibt
 * es keine (seit 1.0 Beta 9): Wer bestohlen wird, spürt es – ein halbes Herz – und hört ihn dreckig lachen.
 */
final class KoboldLang {
    private KoboldLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.kobold", "Kobold", "Kobold");
        text.add("item.kingdomsatwar.kobold_spawn_egg", "Kobold Spawn Egg", "Kobold-Spawn-Ei");
        text.add("death.attack.kingdomsatwar.kobold_pinch", "%1$s was pinched to death by %2$s", "%1$s wurde von %2$s zu Tode gezwickt");
        text.add("death.attack.kingdomsatwar.kobold_pinch.item", "%1$s was pinched to death by %2$s using %3$s",
                "%1$s wurde von %2$s mit %3$s zu Tode gezwickt");
        text.add("subtitles.kingdomsatwar.entity.kobold.ambient", "Kobold whispers", "Kobold tuschelt");
        text.add("subtitles.kingdomsatwar.entity.kobold.giggle", "Kobold giggles", "Kobold kichert");
        text.add("subtitles.kingdomsatwar.entity.kobold.cackle", "Kobold cackles", "Kobold lacht dreckig");
        text.add("subtitles.kingdomsatwar.entity.kobold.snatch", "Kobold snatches something", "Kobold greift zu");
        text.add("subtitles.kingdomsatwar.entity.kobold.hurt", "Kobold squeaks", "Kobold quiekt");
        text.add("subtitles.kingdomsatwar.entity.kobold.death", "Kobold dies", "Kobold stirbt");
        text.add("subtitles.kingdomsatwar.entity.kobold.step", "Bare feet patter", "Nackte Füße tappen");
        text.add("subtitles.kingdomsatwar.entity.kobold.dig", "Little pick strikes stone", "Kleine Hacke schlägt auf Stein");
    }
}
