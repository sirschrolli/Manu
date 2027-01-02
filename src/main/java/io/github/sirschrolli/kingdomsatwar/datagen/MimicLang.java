package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der Mimik (3.4.1): sie selbst, ihr Spawn-Ei, die Meldungen beim Zähmen und der Hinweis, wie man mit ihr umgeht, und die
 * Untertitel ihrer Klänge. (Die Meldung, wenn sie zubeißt, ist die des Truhenmonsters aus den Dungeons.)
 */
final class MimicLang {
    private MimicLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.mimic", "Mimic", "Mimik");
        text.add("item.kingdomsatwar.mimic_spawn_egg", "Mimic Spawn Egg", "Mimik-Spawn-Ei");
        text.add("message.kingdomsatwar.mimic.tamed", "The mimic eats out of your hand – it is yours now.",
                "Die Mimik frisst dir aus der Hand – sie gehört jetzt dir.");
        text.add("message.kingdomsatwar.mimic.hint", "Right-click: open it · Sneak and right-click: it waits as a chest · Gold heals it",
                "Rechtsklick: hineinsehen · Schleichen und Rechtsklick: sie wartet als Truhe · Gold heilt sie");
        text.add("subtitles.kingdomsatwar.entity.mimic.ambient", "Mimic gurgles", "Mimik gurgelt");
        text.add("subtitles.kingdomsatwar.entity.mimic.chomp", "Mimic snaps", "Mimik schnappt zu");
        text.add("subtitles.kingdomsatwar.entity.mimic.roar", "Chest roars", "Truhe brüllt");
        text.add("subtitles.kingdomsatwar.entity.mimic.hurt", "Mimic hurts", "Mimik nimmt Schaden");
        text.add("subtitles.kingdomsatwar.entity.mimic.death", "Mimic dies", "Mimik stirbt");
        text.add("subtitles.kingdomsatwar.entity.mimic.step", "Mimic scuttles", "Mimik trippelt");
        text.add("subtitles.kingdomsatwar.entity.mimic.munch", "Mimic munches gold", "Mimik kaut Gold");
        text.add("subtitles.kingdomsatwar.entity.mimic.creak", "Chest creaks", "Truhe knarrt");
    }
}
