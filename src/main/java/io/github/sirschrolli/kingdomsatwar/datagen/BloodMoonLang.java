package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Blutmonds (seit 2.4.0). */
final class BloodMoonLang {
    private BloodMoonLang() {}

    static void register(HeroLang.Text text) {
        text.add("title.kingdomsatwar.blood_moon", "Blood Moon", "Blutmond");
        text.add("title.kingdomsatwar.blood_moon.subtitle", "Nobody will sleep tonight.", "Heute Nacht findet niemand Schlaf.");
        text.add("message.kingdomsatwar.blood_moon.warning", "The moon will rise blood-red tonight …", "Der Mond geht heute blutrot auf …");
        text.add("message.kingdomsatwar.blood_moon.over", "The blood moon has set.", "Der Blutmond ist untergegangen.");
        text.add("message.kingdomsatwar.blood_moon.no_sleep", "Nobody finds sleep under the blood moon.", "Unter dem Blutmond findet niemand Schlaf.");
        text.add("item.kingdomsatwar.blood_moon_shard", "Blood Moon Shard", "Blutmondsplitter");
        text.add("lore.kingdomsatwar.blood_moon_shard.1", "Left by a monster of the blood moon", "Von einem Monster des Blutmonds");
        text.add("lore.kingdomsatwar.blood_moon_shard.2", "Four of them hold a blood moon amulet", "Vier davon fassen ein Blutmondamulett");
        text.add("command.kingdomsatwar.blood_moon.on", "The blood moon rises tonight.", "Heute Nacht geht der Blutmond auf.");
        text.add("command.kingdomsatwar.blood_moon.off", "The blood moon you called is gone.", "Der herbeigerufene Blutmond ist fort.");
    }
}
