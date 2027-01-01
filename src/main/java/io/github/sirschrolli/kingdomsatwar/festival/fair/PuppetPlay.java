package io.github.sirschrolli.kingdomsatwar.festival.fair;

import net.minecraft.util.Mth;

import org.jspecify.annotations.Nullable;

/**
 * Das Stück im Puppentheater (seit 2.0): „Der Ritter und der Drache“, knapp vierzig Sekunden lang. Wo die Puppen gerade sind, rechnet jedes Bild selbst aus der Zeit seit dem ersten Vorhang; der
 * Server sagt dazu nur die Zeilen an, lässt es klappern und die Kinder rufen. Maße in Modellpunkten, die Mitte der Bühne ist 0, {@code y} die Höhe über den Brettern.
 */
public final class PuppetPlay {
    /** So lange dauert es (Ticks). */
    public static final int LENGTH = 780;
    /** Hier unten sieht man eine Puppe nicht mehr. */
    private static final float DOWN = -13.0f;

    private PuppetPlay() {}

    /** Wann welche Zeile kommt (die Texte stehen in {@code fair.kingdomsatwar.play.N}). */
    private static final int[] LINES = {24, 78, 172, 214, 262, 304, 356, 474, 540, 704};
    /** Wann die Kinder rufen: „Hinter dir!“ */
    public static final int[] SHOUTS = {172, 262};
    /** Die Hiebe: Da klappert Holz auf Holz. */
    public static final int[] BLOWS = {362, 378, 394, 410, 426, 452};
    /** Jetzt fällt der Drache um. */
    public static final int FALL = 456;
    /** Jetzt verbeugen sich beide. */
    public static final int BOW = 704;

    /** Die Nummer der Zeile, die genau jetzt kommt (−1: keine). */
    static int line(long t) {
        for (int i = 0; i < LINES.length; i++) {
            if (LINES[i] == t) {
                return i + 1;
            }
        }
        return -1;
    }

    static int lines() {
        return LINES.length;
    }

    static boolean at(int[] times, long t) {
        for (int time : times) {
            if (time == t) {
                return true;
            }
        }
        return false;
    }

    /** Wo eine Puppe ist: quer, hoch, wohin sie schaut (−1 links, 1 rechts, 0 nach vorn) und wie sie geneigt ist (Grad, im Bild nach rechts). */
    public record Pose(float x, float y, float turn, float tilt) {}

    /** Wegpunkte: Zeit, quer, hoch, Blick, Neigung. Dazwischen geht es weich. */
    private static final float[][] KNIGHT = {
            {0, -4.5f, DOWN, 0, 0}, {14, -4.5f, 0, 0, 0}, {24, -4.5f, 0, 0, 0}, {32, -4.5f, 0, 0, 26}, {42, -4.5f, 0, 0, 0}, {66, -4.5f, 0, 1, 0},
            {96, 4.5f, 0, 1, 0}, {104, 4.5f, 0, -1, 0}, {136, -4.0f, 0, -1, 0}, {190, -4.0f, 0, -1, 0}, {196, -4.0f, 0, 1, 0}, {228, -4.0f, 0, 1, 0},
            {250, 4.0f, 0, 1, 0}, {280, 4.0f, 0, 1, 0}, {286, 4.0f, 0, -1, 0}, {292, 4.0f, 0, -1, 0}, {297, 4.8f, 3.6f, -1, 18}, {302, 5.0f, 0, -1, 8}, {312, 5.0f, 0, -1, 0},
            {317, 5.2f, 3.0f, -1, 16}, {322, 5.0f, 0, -1, 0}, {350, 3.0f, 0, -1, 0}, {440, 2.6f, 0, -1, 0}, {446, 3.6f, 2.0f, -1, 22}, {452, 1.2f, 0, -1, -26}, {462, 2.6f, 0, -1, 0},
            {500, 2.6f, 0, -1, 0}, {512, 2.6f, 0, 0, 0}, {530, 2.6f, 0, 0, 0}, {540, 1.4f, 0, -1, -12}, {560, 1.4f, 0, -1, -12}, {572, 3.0f, 0, 0, 0}, {696, 3.4f, 0, 0, 0},
            {708, 3.4f, 0, 0, 24}, {726, 3.4f, 0, 0, 24}, {738, 3.4f, 0, 0, 0}, {756, 3.4f, 0, 0, 0}, {776, 3.4f, DOWN, 0, 0}};
    private static final float[][] DRAGON = {
            {0, 5.0f, DOWN, -1, 0}, {148, 5.0f, DOWN, -1, 0}, {162, 5.0f, 0, -1, 0}, {186, 4.0f, 0, -1, 0}, {194, 4.0f, DOWN, -1, 0}, {200, -5.0f, DOWN, 1, 0}, {240, -5.0f, DOWN, 1, 0},
            {252, -5.0f, 0, 1, 0}, {292, -3.6f, 0, 1, 0}, {297, -4.6f, 3.6f, 1, -18}, {302, -4.8f, 0, 1, -8}, {312, -4.8f, 0, 1, 0}, {317, -5.0f, 3.0f, 1, -16}, {322, -4.8f, 0, 1, 0},
            {350, -2.8f, 0, 1, 0}, {440, -2.4f, 0, 1, 0}, {452, -2.4f, 0, 1, 0}, {456, -3.2f, 1.0f, 1, -30}, {468, -4.4f, -3.4f, 1, -92}, {536, -4.4f, -3.4f, 1, -92}, {556, -3.4f, 0, 1, 0},
            {572, -3.2f, 0, 0, 0}, {696, -3.4f, 0, 0, 0}, {708, -3.4f, 0, 0, -24}, {726, -3.4f, 0, 0, -24}, {738, -3.4f, 0, 0, 0}, {756, -3.4f, 0, 0, 0}, {776, -3.4f, DOWN, 0, 0}};

    public static @Nullable Pose knight(float t) {
        return t < 0.0f || t > LENGTH ? null : moved(pose(KNIGHT, t), t, 1.0f);
    }

    public static @Nullable Pose dragon(float t) {
        return t < 0.0f || t > LENGTH ? null : moved(pose(DRAGON, t), t, -1.0f);
    }

    private static Pose pose(float[][] path, float t) {
        int i = 0;
        while (i < path.length - 2 && path[i + 1][0] <= t) {
            i++;
        }
        float[] a = path[i];
        float[] b = path[i + 1];
        float u = Mth.clamp((t - a[0]) / Math.max(0.001f, b[0] - a[0]), 0.0f, 1.0f);
        u = u * u * (3.0f - 2.0f * u);
        return new Pose(Mth.lerp(u, a[1], b[1]), Mth.lerp(u, a[2], b[2]), Mth.lerp(u, a[3], b[3]), Mth.lerp(u, a[4], b[4]));
    }

    /** Dazu das Hopsen beim Gehen, das Hauen und Schnappen und der Tanz am Ende. ({@code side}: 1 der Ritter, −1 der Drache) */
    private static Pose moved(Pose pose, float t, float side) {
        float x = pose.x;
        float y = pose.y;
        float tilt = pose.tilt;
        boolean walks = side > 0 && (t > 66 && t < 96 || t > 104 && t < 136 || t > 228 && t < 250 || t > 322 && t < 350) || side < 0 && (t > 166 && t < 186 || t > 322 && t < 350);
        if (walks) {
            y += Math.abs(Mth.sin(t * 0.55f)) * 1.3f;
            tilt += Mth.sin(t * 0.55f) * 6.0f;
        }
        if (t > 136 && t < 190 && side > 0) {
            tilt += Mth.sin(t * 0.2f) * 5.0f;                                                 // (er schaut nach links und nach rechts, nur nicht nach hinten)
        }
        if (t > 354 && t < 436) {
            // klatsch, klatsch: Beim Hieb fährt der Ritter vor und der Drache zurück, dazwischen ist es umgekehrt
            float beat = (t - 354.0f) / 16.0f;
            float u = beat - Mth.floor(beat);
            float hit = u < 0.5f ? Mth.sin(u * 2.0f * Mth.PI) : 0.0f;
            float snap = u >= 0.5f ? Mth.sin((u - 0.5f) * 2.0f * Mth.PI) : 0.0f;
            x += side > 0 ? -1.5f * hit + 1.1f * snap : -0.9f * hit + 1.4f * snap;
            tilt += side > 0 ? -24.0f * hit + 12.0f * snap : -14.0f * hit + 20.0f * snap;
        }
        if (t > 578 && t < 690) {
            // Arm in Arm: beide wiegen sich im selben Takt
            float in = Mth.clamp(Math.min(t - 578.0f, 690.0f - t) / 10.0f, 0.0f, 1.0f);
            y += Math.abs(Mth.sin(t * 0.272f)) * 2.0f * in;
            tilt += Mth.sin(t * 0.272f) * 13.0f * in;
            x += Mth.sin(t * 0.136f) * 1.1f * in;
        }
        return new Pose(x, y, pose.turn, tilt);
    }
}
