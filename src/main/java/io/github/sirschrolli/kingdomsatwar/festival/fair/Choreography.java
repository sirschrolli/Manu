package io.github.sirschrolli.kingdomsatwar.festival.fair;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Der Reigen auf dem Dorffest (seit 2.0), Schlag für Schlag zur Musik {@code music/fest_tanz} (gesetzt in tools/audio/fest_music.py): links herum, rechts herum, alle in die Mitte, auf der Stelle
 * springen. Server und Spiel rechnen dasselbe: Der Server führt die Festgäste, jedes Spiel seinen eigenen Spieler, wenn er mittanzt.
 */
public final class Choreography {
    /** Ein Schlag der Musik in Ticks (drei Achtel bei 312 Achteln in der Minute). */
    public static final double BEAT = 3.0 * 60.0 / 312.0 * 20.0;
    /** So viele Schläge dauert der Tanz mit dem Jubel am Ende. */
    public static final int BEATS = 176;
    /** So weit (Blöcke) kommt man je Schlag im Kreis voran. */
    private static final double STEP = 0.9;
    /** So weit stehen zwei Nachbarn auseinander, damit sich ihre Hände treffen. */
    private static final double REACH = 1.58;

    /** Eine Figur: die Bewegung (für Festgäste und Spieler gleich benannt) und wie viele Schläge eine Schleife davon dauert. */
    public enum Figure {
        WAIT("tanzt_mitte", 0), LEFT("tanzt_reigen", 1), RIGHT("tanzt_reigen2", 1), CENTRE("tanzt_mitte", 8), JUMP("tanzt_springt", 4), CHEER("tanzt_mitte", 0);

        public final String clip;
        final int beats;

        Figure(String clip, int beats) {
            this.clip = clip;
            this.beats = beats;
        }
    }

    /** Bis zu welchem Schlag welche Figur geht: Vorspiel, dann die Teile A A B B C C D D A B und der Schluss. */
    private static final int[] UNTIL = {8, 24, 40, 56, 72, 104, 120, 136, 152, 160, 168, BEATS};
    private static final Figure[] FIGURES = {Figure.WAIT, Figure.LEFT, Figure.RIGHT, Figure.CENTRE, Figure.LEFT, Figure.JUMP, Figure.RIGHT, Figure.CENTRE, Figure.LEFT, Figure.CENTRE, Figure.JUMP,
            Figure.CHEER};

    private Choreography() {}

    /** Der wievielte Schlag seit dem ersten Ton. */
    public static double beat(double ticks) {
        return ticks / BEAT;
    }

    private static int part(double beat) {
        for (int i = 0; i < UNTIL.length; i++) {
            if (beat < UNTIL[i]) {
                return i;
            }
        }
        return UNTIL.length - 1;
    }

    public static Figure figure(double beat) {
        return FIGURES[part(beat)];
    }

    /** Wie weit die Schleife dieser Figur gerade ist (0 bis 1). */
    public static double phase(double beat) {
        int part = part(beat);
        Figure figure = FIGURES[part];
        if (figure == Figure.WAIT) {
            return 0.0;
        }
        if (figure == Figure.CHEER) {
            return 0.5;                                                                        // die Arme oben
        }
        double from = part == 0 ? 0.0 : UNTIL[part - 1];
        return Mth.positiveModulo((beat - from) / figure.beats, 1.0);
    }

    /** Wie weit sich der Kreis bis zu diesem Schlag gedreht hat (Bogenmaß): links herum zählt vorwärts. */
    public static double turned(double beat, double radius) {
        double way = 0.0;
        double from = 0.0;
        for (int i = 0; i < UNTIL.length && from < beat; i++) {
            double beats = Math.min(beat, UNTIL[i]) - from;
            way += FIGURES[i] == Figure.LEFT ? beats : FIGURES[i] == Figure.RIGHT ? -beats : 0.0;
            from = UNTIL[i];
        }
        return way * STEP / radius;
    }

    /** Wie weit sie gerade von der Mitte weg sind, gemessen am Kreis (1: ganz außen). */
    public static double wide(double beat) {
        if (figure(beat) != Figure.CENTRE) {
            return 1.0;
        }
        double in = Math.sin(Math.PI * phase(beat));
        return 1.0 - 0.32 * in * in;
    }

    /** So groß muss der Kreis für so viele Tänzer sein. */
    public static double radius(int dancers) {
        return Math.max(1.5, REACH / (2.0 * Math.sin(Math.PI / Math.max(3, dancers))));
    }

    /** Wo Tänzer {@code slot} von {@code count} bei diesem Schlag steht. */
    public static Vec3 spot(Vec3 center, double radius, int slot, int count, double beat) {
        double a = Math.PI * 2.0 * slot / count + turned(beat, radius);
        double r = radius * wide(beat);
        return center.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
    }

    /** Wohin er dabei schaut: zur Mitte (Grad). */
    public static float yaw(Vec3 center, double radius, int slot, int count, double beat) {
        double a = Math.PI * 2.0 * slot / count + turned(beat, radius);
        return (float) Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a)));
    }
}
