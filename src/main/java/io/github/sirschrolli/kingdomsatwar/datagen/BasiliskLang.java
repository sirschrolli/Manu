package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte des Basilisken (3.4.0): er selbst, die Steinbilder, sein Auge, die Zustände Versteinerung und Versteinert, die Meldung, wenn
 * man zu Stein wird, die Untertitel seiner Klänge und das Schild an seinem Brunnen.
 */
final class BasiliskLang {
    private BasiliskLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.basilisk", "Basilisk", "Basilisk");
        text.add("entity.kingdomsatwar.stone_statue", "Stone Statue", "Steinbild");
        text.add("item.kingdomsatwar.basilisk_spawn_egg", "Basilisk Spawn Egg", "Basilisken-Spawn-Ei");
        text.add("item.kingdomsatwar.basilisk_eye", "Basilisk Eye", "Basiliskenauge");
        text.add("lore.kingdomsatwar.basilisk_eye.1", "Hold it up to your foes: they turn to stone for a few moments",
                "Halte es den Feinden entgegen: Für Augenblicke werden sie zu Stein");
        text.add("lore.kingdomsatwar.basilisk_eye.2", "Its gaze dwells in it three more times", "Noch dreimal wohnt sein Blick darin");
        text.add("effect.kingdomsatwar.petrifying", "Petrifying", "Versteinerung");
        text.add("effect.kingdomsatwar.petrifying.description", "A basilisk's gaze creeps into your limbs: slower to walk and to strike",
                "Der Blick eines Basilisken kriecht in die Glieder: langsamer gehen und zuschlagen");
        text.add("effect.kingdomsatwar.petrified", "Petrified", "Versteinert");
        text.add("effect.kingdomsatwar.petrified.description", "Turned to stone: no step, no jump, no blow – but the stone takes a quarter of every hit",
                "Ganz zu Stein: kein Schritt, kein Sprung, kein Schlag – doch der Stein hält ein Viertel jedes Treffers ab");
        text.add("message.kingdomsatwar.petrified", "You have turned to stone!", "Du bist zu Stein erstarrt!");
        text.add("subtitles.kingdomsatwar.entity.basilisk.ambient", "Basilisk hisses", "Basilisk zischt");
        text.add("subtitles.kingdomsatwar.entity.basilisk.rear", "Basilisk rears up", "Basilisk richtet sich auf");
        text.add("subtitles.kingdomsatwar.entity.basilisk.gaze", "Basilisk stares", "Basilisk starrt");
        text.add("subtitles.kingdomsatwar.entity.basilisk.bite", "Basilisk bites", "Basilisk beißt");
        text.add("subtitles.kingdomsatwar.entity.basilisk.hurt", "Basilisk hurts", "Basilisk nimmt Schaden");
        text.add("subtitles.kingdomsatwar.entity.basilisk.death", "Basilisk dies", "Basilisk stirbt");
        text.add("subtitles.kingdomsatwar.entity.basilisk.step", "Basilisk walks", "Basilisk schreitet");
        text.add("subtitles.kingdomsatwar.entity.basilisk.petrify", "Stone closes in", "Stein schließt sich");
        text.add("subtitles.kingdomsatwar.entity.basilisk.crumble", "Stone shatters", "Stein zerspringt");
        text.add("subtitles.kingdomsatwar.item.basilisk_eye.glare", "Basilisk eye glares", "Basiliskenauge blickt");
        text.add("sign.kingdomsatwar.basilisk_well.1", "Beware!", "Hütet euch!");
        text.add("sign.kingdomsatwar.basilisk_well.2", "In the well dwells", "Im Brunnen haust");
        text.add("sign.kingdomsatwar.basilisk_well.3", "the basilisk.", "der Basilisk.");
    }
}
