package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Yetis (3.4.3): er selbst, sein Spawn-Ei, der Eisbrocken (als Wesen und als Gegenstand) und die Untertitel seiner Klänge. */
final class YetiLang {
    private YetiLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.yeti", "Yeti", "Yeti");
        text.add("item.kingdomsatwar.yeti_spawn_egg", "Yeti Spawn Egg", "Yeti-Spawn-Ei");
        text.add("entity.kingdomsatwar.ice_chunk", "Ice Chunk", "Eisbrocken");
        text.add("item.kingdomsatwar.ice_chunk", "Ice Chunk", "Eisbrocken");
        text.add("subtitles.kingdomsatwar.entity.yeti.ambient", "Yeti huffs", "Yeti schnauft");
        text.add("subtitles.kingdomsatwar.entity.yeti.roar", "Yeti roars", "Yeti brüllt");
        text.add("subtitles.kingdomsatwar.entity.yeti.hurt", "Yeti growls", "Yeti knurrt");
        text.add("subtitles.kingdomsatwar.entity.yeti.death", "Yeti dies", "Yeti stirbt");
        text.add("subtitles.kingdomsatwar.entity.yeti.step", "Heavy footsteps", "Schwere Schritte");
        text.add("subtitles.kingdomsatwar.entity.yeti.throw", "Yeti hurls", "Yeti schleudert");
        text.add("subtitles.kingdomsatwar.entity.ice_chunk.shatter", "Ice shatters", "Eis zerschellt");
    }
}
