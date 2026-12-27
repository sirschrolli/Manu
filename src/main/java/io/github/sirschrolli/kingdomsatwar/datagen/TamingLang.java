package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Zähmen (1.1): Es dauert länger, dafür sieht man, wie weit das Tier ist. */
final class TamingLang {
    private TamingLang() {}

    static void register(HeroLang.Text text) {
        String m = "message.kingdomsatwar.taming.";
        text.add(m + "wary", "%s is still wary of you", "%s ist noch misstrauisch");
        text.add(m + "warming", "%s is warming to you", "%s wird zutraulicher");
        text.add(m + "almost", "%s almost trusts you", "%s vertraut dir beinahe");
        text.add(m + "trust", "%s begins to trust you (%s of %s)", "%s fasst Vertrauen (%s von %s)");
    }
}
