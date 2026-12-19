package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Verkleidung (3.7.7): der Hinweis an Wappenrock und Umhang, getäuscht, Misstrauen, enttarnt. */
final class DisguiseLang {
    private DisguiseLang() {}

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.garment.disguise", "In a realm's colours its warriors take you for one of their own",
                "In den Farben eines Reichs halten dich seine Krieger für einen der Ihren");
        text.add("message.kingdomsatwar.disguise.fooled", "In the colours of %s the guards take you for one of their own",
                "In den Farben von %s halten dich die Wachen für einen der Ihren");
        text.add("message.kingdomsatwar.disguise.suspicion", "Suspicion %s", "Misstrauen %s");
        text.add("message.kingdomsatwar.disguise.unmasked", "Unmasked! The warriors of %s know you", "Enttarnt! Die Krieger von %s erkennen dich");
    }
}
