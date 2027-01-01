package io.github.sirschrolli.kingdomsatwar.festival.crown;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * Der Plan eines Feuerwerks (seit 2.0): welche Rakete wann wo platzt. Der Server verrät nur, welches Stück gespielt wird und mit welcher Zahl es gewürfelt ist; jedes Spiel rechnet
 * daraus denselben Himmel. Zeiten in Ticks nach dem ersten Ton; das große Feuerwerk folgt der Musik {@code crown/night}: Ein Takt dauert genau vierzig Ticks, ein Schlag zehn.
 *
 * <p>Orte sind vom Platz aus gemeint: {@code x} nach rechts, {@code y} nach oben, {@code z} nach vorn (dorthin, wohin der König schaut).
 */
public final class SkyPlan {
    /** Was am Himmel aufgeht, und wie lange (Ticks) man es sieht. */
    public enum Burst {
        /** Eine runde Blüte, die ihre Farbe wechselt. */
        PEONY(58),
        /** Ein schräger Ring um einen Kern. */
        RING(54),
        /** Goldene Zweige, die lange herabhängen. */
        WILLOW(126),
        /** Ein paar dicke Wedel. */
        PALM(84),
        /** Lauter kleine Blitze. */
        CRACKLE(60),
        /** Silber, das funkelnd fällt. */
        RAIN(136),
        /** Die Krone. */
        CROWN(196),
        /** Der große Schluss: ein Vorhang aus Gold. */
        BROCADE(156);

        public final int life;

        Burst(int life) {
            this.life = life;
        }
    }

    /** Eine Rakete: wann sie steigt und platzt, woher, wohin, was daraus wird, in welchen Farben und wie groß. */
    public record Shell(int launch, int burst, float fromX, float fromZ, float x, float y, float z, Burst kind, int color, int second, float size, int seed) {
        public int end() {
            return this.burst + this.kind.life;
        }
    }

    /** Das große Feuerwerk zur Krönung, das kleine eines Dorffests und eine Fontäne am Boden. */
    public static final int CORONATION = 0;
    public static final int VILLAGE = 1;
    public static final int FOUNTAIN = 2;

    /** Der Drache aus Funken: von … bis (Ticks); wo er endet, geht die Krone auf. */
    public static final int DRAGON_FROM = 800;
    public static final int DRAGON_TO = 1040;
    /** Der letzte Schlag der Musik. */
    public static final int FINALE = 1240;
    /** So lange (Ticks) steigt eine Rakete. */
    public static final int RISE = 28;
    /** So lange sprüht eine Fontäne. */
    public static final int FOUNTAIN_TICKS = 430;

    public static final int GOLD = 0xFFB63A;
    public static final int WHITE = 0xFFF1DC;
    public static final int SILVER = 0xDCE8FF;
    public static final int RED = 0xFF3A2C;
    public static final int BLUE = 0x3C78FF;
    public static final int GREEN = 0x34E076;
    public static final int VIOLET = 0xB050FF;
    public static final int ORANGE = 0xFF7E22;
    public static final int CYAN = 0x30DCE6;
    public static final int PINK = 0xFF5FA8;

    private static final int[][] PAIRS = {{RED, GOLD}, {BLUE, WHITE}, {VIOLET, GOLD}, {GREEN, WHITE}, {GOLD, RED}, {CYAN, VIOLET}, {ORANGE, WHITE}, {PINK, GOLD}};

    private SkyPlan() {}

    /** So lange (Ticks) dauert dieses Feuerwerk. */
    public static int length(int plan) {
        return switch (plan) {
            case CORONATION -> FINALE + Burst.BROCADE.life;
            case VILLAGE -> 330;
            default -> FOUNTAIN_TICKS + 30;
        };
    }

    public static List<Shell> of(int plan, int seed) {
        Build build = new Build(seed);
        if (plan == CORONATION) {
            coronation(build);
        } else if (plan == VILLAGE) {
            village(build);
        }
        build.shells.sort(Comparator.comparingInt(Shell::launch));
        return build.shells;
    }

    private static final class Build {
        private final List<Shell> shells = new ArrayList<>();
        private final RandomSource random;

        private Build(int seed) {
            this.random = RandomSource.create(seed * 7919L + 31L);
        }

        private float any(double from, double to) {
            return (float) (from + this.random.nextDouble() * (to - from));
        }

        /** Sie platzt zur Zeit {@code t}. */
        private void at(int t, double x, double y, double z, Burst kind, int color, int second, double size) {
            this.shells.add(new Shell(t - RISE - this.random.nextInt(4), t, (float) (x * 0.45) + this.any(-2.0, 2.0), (float) (z * 0.72) + this.any(-2.0, 2.0), (float) x, (float) y, (float) z, kind,
                    color, second, (float) size, this.random.nextInt(1 << 24)));
        }

        private int[] pair(int i) {
            return PAIRS[Math.floorMod(i, PAIRS.length)];
        }
    }

    private static void coronation(Build b) {
        // Takt 1 bis 4: Ein Horn ruft in die Nacht, zwei goldene Weiden antworten
        b.at(40, -11, 33, 48, Burst.WILLOW, GOLD, GOLD, 1.0);
        b.at(80, 1, 25, 54, Burst.CRACKLE, GOLD, WHITE, 0.7);
        b.at(120, 12, 37, 48, Burst.WILLOW, GOLD, WHITE, 1.1);
        // Takt 5 bis 12: das Thema, auf jeden halben Takt eine Blüte, hin und her
        for (int i = 0; i < 16; i++) {
            double side = (i % 2 == 0 ? -1 : 1) * (7.0 + 3.5 * (i % 4) + b.any(-1.5, 1.5));
            Burst kind = i % 4 == 3 ? Burst.RING : i % 8 == 6 ? Burst.CRACKLE : i == 8 ? Burst.PALM : Burst.PEONY;
            int[] c = b.pair(i);
            b.at(160 + i * 20, side, 29.0 + b.any(0.0, 13.0), 46.0 + b.any(-3.0, 7.0), kind, c[0], c[1], 0.9 + b.any(0.0, 0.25));
        }
        // Takt 13 bis 16: immer dichter und höher, auf jeden Schlag ein Paar
        for (int i = 0; i < 16; i++) {
            int[] c = b.pair(i / 2 + 2);
            for (int s = -1; s <= 1; s += 2) {
                if (i % 2 == 0 || i >= 8) {
                    b.at(480 + i * 10, s * (5.0 + i * 1.5), 27.0 + i * 1.0, 50.0 + b.any(-2.0, 4.0), i % 4 == 2 ? Burst.RING : Burst.PEONY, c[0], c[1], 0.78 + i * 0.015);
                }
            }
        }
        // Takt 17 bis 20: Stille, es regnet Silber
        b.at(640, 0, 45, 52, Burst.RAIN, SILVER, WHITE, 1.5);
        b.at(662, -20, 40, 54, Burst.RAIN, SILVER, WHITE, 1.1);
        b.at(684, 20, 41, 54, Burst.RAIN, SILVER, WHITE, 1.1);
        b.at(720, -12, 38, 50, Burst.WILLOW, GOLD, GOLD, 0.95);
        b.at(760, 12, 38, 50, Burst.WILLOW, GOLD, GOLD, 0.95);
        // Takt 21 bis 26: der Drache; die Trommeln bekommen rote Blitze
        b.at(880, -27, 26, 58, Burst.CRACKLE, ORANGE, RED, 0.9);
        b.at(920, 27, 26, 58, Burst.CRACKLE, ORANGE, RED, 0.9);
        b.at(1000, -24, 30, 60, Burst.CRACKLE, GOLD, RED, 1.0);
        b.at(1020, 24, 30, 60, Burst.CRACKLE, GOLD, RED, 1.0);
        // Takt 27 bis 31: die Krone, und links und rechts auf jeden Schlag eine Salve
        b.at(DRAGON_TO, 0, 40, 50, Burst.CROWN, GOLD, WHITE, 1.45);
        for (int i = 2; i < 19; i++) {
            int[] c = b.pair(i);
            int s = i % 2 == 0 ? -1 : 1;
            b.at(DRAGON_TO + i * 10, s * b.any(25.0, 37.0), b.any(25.0, 44.0), 52.0 + b.any(0.0, 8.0), i % 5 == 4 ? Burst.RING : i % 5 == 1 ? Burst.CRACKLE : Burst.PEONY, c[0], c[1], 0.95);
        }
        // der letzte Schlag: alles auf einmal
        for (int i = -2; i <= 2; i++) {
            b.at(FINALE + Math.abs(i) * 2, i * 15.0, 42.0 - Math.abs(i) * 3.0, 54.0, Burst.BROCADE, GOLD, WHITE, i == 0 ? 1.25 : 0.95);
        }
        for (int i = 0; i < 6; i++) {
            int[] c = b.pair(i);
            b.at(FINALE + 8 + i * 5, (i % 2 == 0 ? -1 : 1) * b.any(4.0, 30.0), b.any(24.0, 46.0), 50.0 + b.any(0.0, 8.0), i % 3 == 0 ? Burst.CRACKLE : Burst.PEONY, c[0], c[1], 1.0);
        }
    }

    /** Ein Dorffest: ein paar Raketen, niedriger und näher. */
    private static void village(Build b) {
        int t = RISE + 4;
        int first = b.random.nextInt(PAIRS.length);
        for (int i = 0; i < 9; i++) {
            int[] c = b.pair(first + i);
            Burst kind = i == 8 ? Burst.WILLOW : switch (b.random.nextInt(6)) {
                case 0 -> Burst.RING;
                case 1 -> Burst.CRACKLE;
                case 2 -> Burst.PALM;
                default -> Burst.PEONY;
            };
            b.at(t, b.any(-15.0, 15.0), b.any(23.0, 32.0), 30.0 + b.any(0.0, 12.0), kind, i == 8 ? GOLD : c[0], c[1], i == 8 ? 0.95 : b.any(0.6, 0.85));
            t += i == 6 ? 8 : 14 + b.random.nextInt(18);
        }
    }

    // =====================================================================================
    // Der Weg des Drachen
    // =====================================================================================

    /** Wo er wann ist: (Tick, x, y, z). Er kommt von hinten über die Köpfe, steigt, zieht einen Kreis und stößt dorthin empor, wo die Krone aufgeht. */
    private static final float[][] WAY = {
            {DRAGON_FROM - 40, -42, 17, -62}, {DRAGON_FROM, -19, 17, -33}, {836, -2, 18, -5}, {864, 10, 22, 17}, {892, 22, 29, 33}, {918, 17, 35, 50}, {942, -5, 35, 55}, {966, -24, 29, 42},
            {990, -17, 23, 25}, {1010, 1, 23, 22}, {1026, 8, 29, 33}, {DRAGON_TO, 0, 40, 50}, {DRAGON_TO + 20, -5, 56, 60}};

    /** Der Ort des Drachen (sein Kopf) zur Zeit {@code t}, glatt durch alle Punkte; in {@code out} x, y, z. */
    public static void dragon(float t, float[] out) {
        int i = 1;
        while (i < WAY.length - 2 && t > WAY[i + 1][0]) {
            i++;
        }
        float[] a = WAY[i - 1];
        float[] b = WAY[i];
        float[] c = WAY[i + 1];
        float[] d = WAY[Math.min(i + 2, WAY.length - 1)];
        float span = c[0] - b[0];
        float u = (t - b[0]) / span;
        for (int k = 1; k <= 3; k++) {
            // (die Punkte liegen verschieden weit auseinander: Die Steigung an einem Punkt geht über seine beiden Nachbarn)
            float m0 = (c[k] - a[k]) / (c[0] - a[0]) * span;
            float m1 = d[0] == b[0] ? 0.0f : (d[k] - b[k]) / (d[0] - b[0]) * span;
            if (u < 0.0f) {
                out[k - 1] = b[k] + m0 * u;
            } else {
                float u2 = u * u;
                float u3 = u2 * u;
                out[k - 1] = (2 * u3 - 3 * u2 + 1) * b[k] + (u3 - 2 * u2 + u) * m0 + (-2 * u3 + 3 * u2) * c[k] + (u3 - u2) * m1;
            }
        }
    }
}
