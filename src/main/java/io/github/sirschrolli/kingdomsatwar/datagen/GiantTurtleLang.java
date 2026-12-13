package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Riesenschildkröte (3.4.5): sie selbst, ihr Spawn-Ei und die Untertitel ihrer Klänge. */
final class GiantTurtleLang {
    private GiantTurtleLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.giant_turtle", "Giant Turtle", "Riesenschildkröte");
        text.add("item.kingdomsatwar.giant_turtle_spawn_egg", "Giant Turtle Spawn Egg", "Riesenschildkröten-Spawn-Ei");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.ambient", "Giant turtle breathes", "Riesenschildkröte atmet");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.hurt", "Giant turtle hisses", "Riesenschildkröte zischt");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.death", "Giant turtle dies", "Riesenschildkröte stirbt");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.swim", "Giant turtle swims", "Riesenschildkröte schwimmt");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.dash", "Giant turtle surges", "Riesenschildkröte schießt voran");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.dash_ready", "Giant turtle is ready", "Riesenschildkröte ist bereit");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.eat", "Giant turtle eats", "Riesenschildkröte frisst");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.step", "Giant turtle crawls", "Riesenschildkröte kriecht");
        text.add("subtitles.kingdomsatwar.entity.giant_turtle.hide", "Giant turtle hides in its shell", "Riesenschildkröte zieht sich zurück");
    }
}
