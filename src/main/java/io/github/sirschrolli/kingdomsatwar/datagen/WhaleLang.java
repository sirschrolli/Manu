package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Wale (seit 2.0): Namen, Spawn-Eier, Untertitel und was der Befehl {@code /kaw wal} sagt. */
final class WhaleLang {
    private WhaleLang() {}

    private static void whale(WarLang.Text text, String id, String english, String deutsch, String egg) {
        text.add("entity.kingdomsatwar." + id, english, deutsch);
        text.add("item.kingdomsatwar." + id + "_spawn_egg", english + " Spawn Egg", egg + "-Spawn-Ei");
    }

    private static void subtitle(WarLang.Text text, String sound, String english, String deutsch) {
        text.add("subtitles.kingdomsatwar." + sound, english, deutsch);
    }

    static void register(WarLang.Text text) {
        whale(text, "humpback_whale", "Humpback Whale", "Buckelwal", "Buckelwal");
        whale(text, "sperm_whale", "Sperm Whale", "Pottwal", "Pottwal");
        whale(text, "blue_whale", "Blue Whale", "Blauwal", "Blauwal");
        whale(text, "orca", "Orca", "Schwertwal", "Schwertwal");
        whale(text, "narwhal", "Narwhal", "Narwal", "Narwal");
        subtitle(text, "entity.whale.blow", "Whale blows", "Wal bläst");
        subtitle(text, "entity.whale.leap", "Whale leaps", "Wal springt");
        subtitle(text, "entity.whale.crash", "Whale crashes down", "Wal schlägt aufs Wasser");
        subtitle(text, "entity.whale.slap", "Water slaps", "Flosse klatscht aufs Wasser");
        subtitle(text, "entity.whale.clicks", "Sperm whale clicks", "Pottwal klickt");
        subtitle(text, "entity.whale.tusk", "Tusks cross", "Stoßzähne kreuzen sich");
        subtitle(text, "entity.whale.song", "Whale sings", "Wal singt");
        subtitle(text, "entity.whale.deep_song", "Blue whale calls from the deep", "Blauwal ruft in der Tiefe");
        subtitle(text, "entity.whale.hurt", "Whale hurts", "Wal wird verletzt");
        subtitle(text, "entity.whale.death", "Whale dies", "Wal stirbt");
        subtitle(text, "entity.orca.call", "Orca calls", "Schwertwal ruft");
        subtitle(text, "entity.orca.bite", "Orca bites", "Schwertwal beißt");
        subtitle(text, "entity.narwhal.call", "Narwhal whistles", "Narwal pfeift");
        text.add("command.kingdomsatwar.whale.here", "%s × %s, %s blocks away", "%s × %s, %s Blöcke entfernt");
        text.add("command.kingdomsatwar.whale.no_sea", "The sea here is not deep enough for whales.", "Das Meer ist hier nicht tief genug für Wale.");
        text.add("command.kingdomsatwar.whale.watch", "Watch: %s", "Schau hin: %s");
        text.add("command.kingdomsatwar.whale.nobody", "No whale nearby can do that.", "Kein Wal in der Nähe kann das.");
    }
}
