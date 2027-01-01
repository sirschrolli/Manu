package io.github.sirschrolli.kingdomsatwar.festival.ball;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Der Tanz auf dem Hofball (seit 2.0), Achtel für Achtel zur Musik {@code fair.ball} (gesetzt in tools/audio/fest_music.py, {@code hofball}): Erst schreiten die Paare Hand in Hand und gehen
 * umeinander, dann folgt der Springtanz. Außen geht die Dame, innen der Herr; er hält ihre Linke hoch in seiner Rechten. Server und Spiel rechnen dasselbe.
 */
public final class BallDance {
    /** Ein Achtel der Musik in Ticks (168 in der Minute). */
    public static final double EIGHTH = 60.0 / 168.0 * 20.0;
    /** Ein Takt des Springtanzes und ein Teil davon (acht Takte), gemessen in Achteln des Schreittanzes. */
    static final double BAR = 6.0 * 0.62;
    static final double PART = 8.0 * BAR;
    /** So lang ist der Schreittanz. */
    static final double PAVANE = 256.0;
    /** So weit (Blöcke) kommt ein Paar je Achtel beim Schreiten voran; so weit trägt ein Schrittpaar beim Umeinandergehen. */
    private static final double PACE = 18.0 / 16.0 / 4.0;
    private static final double STRIDE = 20.0 / 16.0;
    /** So lange (Achtel) dauert es, bis alle von einer Figur in die nächste gefunden haben. */
    private static final double BLEND = 2.6;

    public enum Figure {
        /** Hand in Hand die Bahn entlang; zweimal umeinander herum; sich voreinander verneigen; am Platz springen; springend die Plätze tauschen und zurück; dreimal flink umeinander. */
        PROMENADE(0.735), TURN(0.775), HONOUR(0.95), LEAP(0.95), CROSS(0.95), SPIN(0.775);

        /** So weit steht jeder von der Mitte des Paars weg. */
        final double wide;

        Figure(double wide) {
            this.wide = wide;
        }

        /** Dasselbe auf dieser Tanzfläche: In einem schmalen Saal, wo die Paare dicht aneinander vorbeigehen, stehen sich die beiden etwas näher. */
        double wide(double radius) {
            return this == HONOUR || this == LEAP || this == CROSS ? Math.min(this.wide, radius - 0.42) : this.wide;
        }
    }

    /** Bis zu welchem Achtel welche Figur geht. */
    private static final double[] UNTIL = {64.0, 96.0, 160.0, 192.0, 240.0, PAVANE, PAVANE + PART, PAVANE + 2.0 * PART, PAVANE + 3.0 * PART, PAVANE + 4.0 * PART};
    private static final Figure[] FIGURES = {Figure.PROMENADE, Figure.TURN, Figure.PROMENADE, Figure.TURN, Figure.PROMENADE, Figure.HONOUR, Figure.LEAP, Figure.CROSS, Figure.SPIN, Figure.LEAP,
            Figure.HONOUR};
    /** Wann die Musik mit ihrem Schlussakkord endet, und wann nach der Verbeugung alles vorbei ist. */
    public static final double END = PAVANE + 4.0 * PART;
    public static final double BEATS = END + 11.0;
    /** Zu diesen Achteln verneigen sie sich voreinander. */
    public static final double[] BOWS = {PAVANE - 12.0, END + 1.0};

    /**
     * Wo einer gerade ist.
     *
     * @param clip seine Bewegung, {@code phase} wie weit sie ist (0 bis 1; negativ: sie läuft von selbst)
     * @param course wohin das Paar schreitet (Grad): Danach richtet sich die Kamera
     */
    public record Step(Vec3 at, float yaw, String clip, double phase, float course) {}

    private BallDance() {}

    /** Das wievielte Achtel seit dem ersten Ton. */
    public static double beat(double ticks) {
        return ticks / EIGHTH;
    }

    private static int part(double beat) {
        for (int i = 0; i < UNTIL.length; i++) {
            if (beat < UNTIL[i]) {
                return i;
            }
        }
        return UNTIL.length;
    }

    public static Figure figure(double beat) {
        return FIGURES[part(beat)];
    }

    /** Wie weit das Paar bis zu diesem Achtel auf der Bahn vorangekommen ist. */
    static double gone(double beat) {
        double way = 0.0;
        double from = 0.0;
        for (int i = 0; i < UNTIL.length && from < beat; i++) {
            if (FIGURES[i] == Figure.PROMENADE) {
                way += Math.min(beat, UNTIL[i]) - from;
            }
            from = UNTIL[i];
        }
        return way * PACE;
    }

    /** Weich los, gleichmäßig, weich an (0 bis 1). */
    private static double ease(double x) {
        double r = 0.1;
        double k = Math.clamp(x, 0.0, 1.0);
        double full = 1.0 - r;
        return k < r ? k * k / (2.0 * r * full) : k > 1.0 - r ? 1.0 - (1.0 - k) * (1.0 - k) / (2.0 * r * full) : (k - r / 2.0) / full;
    }

    private static double smooth(double x) {
        double k = Math.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** Wie weit (Bogenmaß) jeder in dieser Figur schon um die Mitte des Paars gegangen ist. */
    private static double turned(Figure figure, double t, double lasts) {
        return switch (figure) {
            case TURN -> Math.PI * 4.0 * ease(t / lasts);
            case CROSS -> t < lasts / 2.0 ? Math.PI * ease(2.0 * t / lasts) : Math.PI * (1.0 + ease(2.0 * t / lasts - 1.0));
            case SPIN -> Math.PI * 6.0 * ease(t / lasts);
            default -> 0.0;
        };
    }

    private static float yaw(double x, double z) {
        return (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90.0f;
    }

    /** Wohin man in dieser Figur schaut; {@code a}: wo man von der Mitte des Paars aus steht. */
    private static float looks(Figure figure, double a, Vec3 out) {
        return switch (figure) {
            case PROMENADE -> yaw(out.z, -out.x);
            case TURN, SPIN -> yaw(-Math.sin(a), Math.cos(a));
            default -> yaw(-Math.cos(a), -Math.sin(a));
        };
    }

    /** Wo der Herr oder die Dame von Paar {@code pair} bei diesem Achtel ist. */
    public static Step step(BallFloor floor, int pair, boolean lady, double beat) {
        int part = part(beat);
        double from = part == 0 ? 0.0 : UNTIL[part - 1];
        double lasts = part < UNTIL.length ? UNTIL[part] - from : 32.0;
        double t = beat - from;
        Figure now = FIGURES[part];
        Figure before = part == 0 ? now : FIGURES[part - 1];
        BallFloor.Spot spot = floor.spot(floor.length() * pair / floor.pairs() + gone(beat));
        double around = turned(now, t, lasts);
        double a = Mth.atan2(spot.out().z, spot.out().x) + (lady ? 0.0 : Math.PI) + around;
        double k = smooth(t / BLEND);
        double wide = Mth.lerp(k, before.wide(floor.radius()), now.wide(floor.radius()));
        float yaw = looks(now, a, spot.out());
        if (k < 1.0) {
            float old = looks(before, a, spot.out());
            // (wer ganz kehrtmacht, dreht sich immer gleich herum)
            float turn = Mth.wrapDegrees(yaw - old);
            yaw = old + (float) k * (turn < -135.0f ? turn + 360.0f : turn);
        }
        String who = lady ? "_f" : "_m";
        String clip;
        double phase;
        switch (now) {
            case PROMENADE -> {
                clip = "schreitet" + who + (beat < 0.0 ? "_steht" : "");
                phase = beat < 0.0 ? -1.0 : Mth.positiveModulo(t / 4.0, 1.0);
            }
            case TURN, SPIN -> {
                clip = "umkreist" + who;
                phase = Mth.positiveModulo(around * now.wide / STRIDE, 1.0);
            }
            case LEAP, CROSS -> {
                clip = "springt" + who;
                phase = Mth.positiveModulo(t / BAR, 1.0);
            }
            default -> {
                clip = "steht";
                phase = -1.0;
            }
        }
        return new Step(new Vec3(spot.at().x + Math.cos(a) * wide, floor.center().y, spot.at().z + Math.sin(a) * wide), yaw, clip, phase, yaw(spot.out().z, -spot.out().x));
    }
}
