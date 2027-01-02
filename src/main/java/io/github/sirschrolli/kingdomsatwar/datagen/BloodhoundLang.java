package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Bluthunds (3.4.8): er selbst, sein Spawn-Ei, die Meldungen der Fährte und die Untertitel seiner Klänge. */
final class BloodhoundLang {
    private BloodhoundLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.bloodhound", "Bloodhound", "Bluthund");
        text.add("item.kingdomsatwar.bloodhound_spawn_egg", "Bloodhound Spawn Egg", "Bluthund-Spawn-Ei");
        text.add("message.kingdomsatwar.bloodhound.trail", "%s has picked up the trail of %s's gang!",
                "%s hat die Fährte der Bande von %s aufgenommen!");
        text.add("message.kingdomsatwar.bloodhound.cold", "%s sniffs the poster and whines – this trail has gone cold.",
                "%s schnüffelt am Steckbrief und winselt – die Fährte ist kalt.");
        text.add("message.kingdomsatwar.bloodhound.found", "%s bays – the bandit camp is near!",
                "%s schlägt an – das Lager der Banditen ist nah!");
        text.add("subtitles.kingdomsatwar.entity.bloodhound.bay", "Bloodhound bays", "Bluthund schlägt an");
        text.add("subtitles.kingdomsatwar.entity.bloodhound.sniff", "Bloodhound sniffs", "Bluthund schnüffelt");
    }
}
