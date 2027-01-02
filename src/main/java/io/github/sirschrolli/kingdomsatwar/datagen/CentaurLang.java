package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Zentauren (3.4.6): sie selbst, ihr Spawn-Ei und die Untertitel ihrer Klänge. */
final class CentaurLang {
    private CentaurLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.centaur", "Centaur", "Zentaur");
        text.add("item.kingdomsatwar.centaur_spawn_egg", "Centaur Spawn Egg", "Zentauren-Spawn-Ei");
        text.add("subtitles.kingdomsatwar.entity.centaur.ambient", "Centaur hums", "Zentaur summt");
        text.add("subtitles.kingdomsatwar.entity.centaur.hurt", "Centaur grunts", "Zentaur stöhnt");
        text.add("subtitles.kingdomsatwar.entity.centaur.death", "Centaur dies", "Zentaur stirbt");
        text.add("subtitles.kingdomsatwar.entity.centaur.horn", "Centaur sounds the war horn", "Zentaur bläst das Kriegshorn");
        text.add("subtitles.kingdomsatwar.entity.centaur.gift", "Centaur laughs", "Zentaur lacht");
    }
}
