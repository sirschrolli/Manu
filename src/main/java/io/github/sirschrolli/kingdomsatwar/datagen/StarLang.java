package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Sternbilder (3.6.4): ihre Namen, was sie beim Finden sagen, das Fernrohr-Bild und die Sternkarte. */
final class StarLang {
    private StarLang() {}

    static void register(HeroLang.Text text) {
        // die acht Sternbilder
        text.add("constellation.kingdomsatwar.ship", "Ship", "Schiff");
        text.add("constellation.kingdomsatwar.crown", "Crown", "Krone");
        text.add("constellation.kingdomsatwar.stag", "Stag", "Hirsch");
        text.add("constellation.kingdomsatwar.bear", "Bear", "Bär");
        text.add("constellation.kingdomsatwar.dragon", "Dragon", "Drache");
        text.add("constellation.kingdomsatwar.owl", "Owl", "Eule");
        text.add("constellation.kingdomsatwar.bow", "Bow", "Bogen");
        text.add("constellation.kingdomsatwar.wolf", "Wolf", "Wolf");
        // beim Finden
        text.add("message.kingdomsatwar.constellation.blessing", "The %s blesses you until dawn: %s",
                "Das Sternbild %s segnet dich bis zum Morgen: %s");
        text.add("message.kingdomsatwar.constellation.found", "New constellation: %s – tonight's blessing: %s",
                "Neues Sternbild: %s – Segen dieser Nacht: %s");
        text.add("message.kingdomsatwar.constellation.again", "You already know the %s – tonight's blessing: %s",
                "Das Sternbild %s kennst du schon – Segen dieser Nacht: %s");
        text.add("message.kingdomsatwar.constellation.watching", "The %s watches over you tonight", "Das Sternbild %s wacht heute Nacht über dich");
        // im Fernrohr
        text.add("gui.kingdomsatwar.constellation.blessing", "Blessing: %s", "Segen: %s");
        text.add("gui.kingdomsatwar.constellation.watch", "Hold your gaze steady …", "Halte den Blick ruhig …");
        text.add("gui.kingdomsatwar.constellation.known", "Already on your star chart", "Schon auf deiner Sternkarte");
        text.add("gui.kingdomsatwar.constellation.tonight", "Watches over you tonight", "Wacht heute Nacht über dich");
        text.add("gui.kingdomsatwar.constellation.blessed", "You are already blessed tonight", "Heute Nacht bist du schon gesegnet");
        // die Sternkarte
        text.add("item.kingdomsatwar.star_chart", "Star Chart", "Sternkarte");
        text.add("lore.kingdomsatwar.star_chart.1", "Where the constellations stand at night", "Wo die Sternbilder nachts stehen");
        text.add("lore.kingdomsatwar.star_chart.2", "Find them with a spyglass", "Finde sie mit einem Fernrohr");
        text.add("gui.kingdomsatwar.star_chart.title", "Star Chart", "Sternkarte");
        text.add("gui.kingdomsatwar.star_chart.count", "%s of %s found", "%s von %s gefunden");
        text.add("gui.kingdomsatwar.star_chart.hour", "%s:00", "%s Uhr");
        text.add("gui.kingdomsatwar.star_chart.north", "North", "Norden");
        text.add("gui.kingdomsatwar.star_chart.south", "South", "Süden");
        text.add("gui.kingdomsatwar.star_chart.tonight", "Tonight the %s blesses you: %s", "Heute Nacht segnet dich das Sternbild %s: %s");
        text.add("gui.kingdomsatwar.star_chart.none", "No constellation has blessed you tonight yet",
                "Heute Nacht hat dich noch kein Sternbild gesegnet");
        text.add("gui.kingdomsatwar.star_chart.hint", "Look for them at night through a spyglass – the first one each night blesses you until dawn",
                "Such sie nachts durch ein Fernrohr – das erste jeder Nacht segnet dich bis zum Morgen");
        text.add("gui.kingdomsatwar.star_chart.unknown", "Unknown constellation", "Unbekanntes Sternbild");
        text.add("gui.kingdomsatwar.star_chart.best", "Highest around %s:00", "Am höchsten gegen %s Uhr");
        text.add("gui.kingdomsatwar.star_chart.find", "Look at it through a spyglass", "Schau es durch ein Fernrohr an");
    }
}
