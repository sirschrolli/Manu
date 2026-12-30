package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.List;

/**
 * Was in einer Welt nur alle paar Minuten geschieht – und dann richtig (seit 2.0): kein einzelner Laut, sondern ein kleiner Ablauf, der sich durch die
 * Welt bewegt. Wie oft wo, steht in {@link Realm}; was dabei zu hören ist, spielt {@code client/ambience/Happenings}.
 */
public enum Happening {
    /** Der Fels bebt: Es grollt, reißt, Steine und Glut kommen von der Decke. */
    QUAKE(false, "cave_rumble", "nether_crack", "ember_fall", "cave_pebble"),
    /** Ein Brocken bricht von einer Insel und stürzt ins Nichts – ohne Aufschlag. */
    BOULDER(false, "rock_grind", "void_fall"),
    /** Endermen in der Ferne: Es schnarrt, verschwindet und ist plötzlich woanders. */
    ENDERMEN(true, "end_chatter", "end_blink"),
    /** Schritte und Atem hinter einem, bis man sich umdreht. */
    STALKER(true, "cave_breath"),
    /** Ein Riese zieht vorbei, weit weg: schwere Schritte, ein Atemzug – oder über dem Nichts gewaltige Schwingen. */
    GIANT(true, "giant_step", "giant_breath", "dragon_wings"),
    /** Die Welt reißt auf. Danach ist es totenstill. */
    BREAK(true, "world_swell", "world_crack", "cave_rumble"),
    /** Stimmen rufen: ein Lied, das rückwärts läuft, dann Flüstern links, rechts, dicht hinter einem. */
    CALLING(true, "reverse_song", "cave_whisper"),
    /** Bei Nacht singen Feen zwischen den Bäumen, eine nach der anderen. */
    FAE_CHOIR(false, "fae_choir"),
    /** Etwas Riesiges gleitet in der Tiefe unter einem durch. */
    DEEP_GIANT(true, "deep_giant", "sub_creak");

    private final boolean eerie;
    private final List<String> sounds;

    Happening(boolean eerie, String... sounds) {
        this.eerie = eerie;
        this.sounds = List.of(sounds);
    }

    /** Fällt es unter „Unheimliches“ (abschaltbar)? */
    public boolean eerie() {
        return this.eerie;
    }

    /** Welche Einzelklänge es braucht. */
    public List<String> sounds() {
        return this.sounds;
    }
}
