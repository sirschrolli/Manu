package io.github.sirschrolli.kingdomsatwar.sky;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.joml.Vector3f;

/**
 * Die acht Sternbilder (seit 3.6.4). Jedes steht an seinem Platz am Nachthimmel und zieht mit den Sternen über ihn hinweg: {@code hour} ist
 * der Sternenwinkel (Grad), zu dem es am höchsten steht (180: um Mitternacht), {@code tilt}, wie weit es dann vom Zenit nach Süden (+) bzw.
 * Norden (−) geneigt ist. Seine Sterne liegen in Grad um die Mitte (x nach rechts, y nach oben), die Linien verbinden sie. Wer es nachts
 * durch ein Fernrohr findet, den segnet es bis zum Morgen ({@link Stargazing}).
 */
public enum Constellation {
    /** Das Schiff: Rumpf, Mast und ein dreieckiges Segel – Wasseratmung. */
    SHIP(125.0f, 12.0f, 0xFF8FC8FF, MobEffects.WATER_BREATHING, 0,
            new float[][] {{-8, -2}, {8, -2}, {-6, -5}, {6, -5}, {0, -2}, {0, 9}, {6, 1}},
            new int[][] {{0, 1}, {0, 2}, {2, 3}, {3, 1}, {4, 5}, {5, 6}, {6, 4}}),
    /** Die Krone: drei Zacken über einem Reif – Glück. */
    CROWN(140.0f, -30.0f, 0xFFFFD970, MobEffects.LUCK, 0,
            new float[][] {{-7, -2}, {-5, 4}, {-3, 0}, {0, 6}, {3, 0}, {5, 4}, {7, -2}},
            new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 0}}),
    /** Der Hirsch: Leib, Läufe, Hals und ein Geweih – Schnelligkeit. */
    STAG(155.0f, 35.0f, 0xFFC8E6A0, MobEffects.SPEED, 0,
            new float[][] {{-5, 0}, {3, 0}, {4, -5}, {-5, -5}, {5, 4}, {7, 5}, {6, 9}, {9, 11}, {4, 11}},
            new int[][] {{0, 1}, {1, 2}, {0, 3}, {1, 4}, {4, 5}, {5, 6}, {6, 7}, {6, 8}}),
    /** Der Bär: der Wagen mit seiner Deichsel – mehr Leben. */
    BEAR(170.0f, -10.0f, 0xFFE8C8A0, MobEffects.HEALTH_BOOST, 0,
            new float[][] {{-9, 4}, {-6, 2}, {-3, 1}, {0, 0}, {1, -4}, {6, -4}, {6, 1}},
            new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 3}}),
    /** Der Drache: Kopf, ein geschwungener Leib, der Schwanz – Feuerresistenz. */
    DRAGON(185.0f, 20.0f, 0xFFFF9A7A, MobEffects.FIRE_RESISTANCE, 0,
            new float[][] {{-10, 6}, {-8, 8}, {-7, 5}, {-4, 3}, {-1, 5}, {2, 2}, {5, 0}, {8, 3}, {10, 1}},
            new int[][] {{0, 1}, {1, 2}, {0, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 8}}),
    /** Die Eule: zwei Augen, Ohren, Schnabel und Leib – Nachtsicht. */
    OWL(200.0f, -35.0f, 0xFFD8C0FF, MobEffects.NIGHT_VISION, 0,
            new float[][] {{-3, 4}, {3, 4}, {-4, 7}, {4, 7}, {0, 2}, {-4, -3}, {4, -3}, {0, -7}},
            new int[][] {{2, 0}, {0, 4}, {4, 1}, {1, 3}, {0, 5}, {1, 6}, {5, 7}, {6, 7}}),
    /** Der Bogen: ein gespannter Bogen mit Sehne – Stärke. */
    BOW(215.0f, 40.0f, 0xFFFFB0C8, MobEffects.STRENGTH, 0,
            new float[][] {{-2, 8}, {2, 5}, {3, 0}, {2, -5}, {-2, -8}, {-3, 0}},
            new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 0}}),
    /** Der Wolf: er heult den Mond an – Widerstand. */
    WOLF(230.0f, -20.0f, 0xFFB8D0E8, MobEffects.RESISTANCE, 0,
            new float[][] {{-8, 0}, {-5, 1}, {2, 1}, {5, 5}, {6, 9}, {2, -5}, {-4, -5}, {4, 7}},
            new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {2, 5}, {1, 6}, {3, 7}});

    private final float hour;
    private final float tilt;
    private final int color;
    private final Holder<MobEffect> blessing;
    private final int amplifier;
    private final float[][] stars;
    private final int[][] lines;

    Constellation(float hour, float tilt, int color, Holder<MobEffect> blessing, int amplifier, float[][] stars, int[][] lines) {
        this.hour = hour;
        this.tilt = tilt;
        this.color = color;
        this.blessing = blessing;
        this.amplifier = amplifier;
        this.stars = stars;
        this.lines = lines;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Der Sternenwinkel (Grad), zu dem es am höchsten steht. */
    public float hour() {
        return this.hour;
    }

    public float tilt() {
        return this.tilt;
    }

    /** Die Farbe, in der es auf der Sternkarte und im Fernrohr leuchtet (ARGB). */
    public int color() {
        return this.color;
    }

    /** Sein Segen (ein Effekt bis zum Morgen). */
    public Holder<MobEffect> blessing() {
        return this.blessing;
    }

    public int amplifier() {
        return this.amplifier;
    }

    /** Seine Sterne, in Grad um die Mitte (x, y). */
    public float[][] stars() {
        return this.stars;
    }

    /** Seine Linien (je zwei Sterne). */
    public int[][] lines() {
        return this.lines;
    }

    /** Das Bit dieses Sternbilds in der Liste der gefundenen. */
    public int bit() {
        return 1 << this.ordinal();
    }

    /** „Der Drache“ */
    public MutableComponent displayName() {
        return Component.translatable("constellation.kingdomsatwar." + this.id());
    }

    /** „Am höchsten um Mitternacht“ u. Ä. – wann man es am besten sieht (die Stunde, zu der es am höchsten steht). */
    public int bestHour() {
        // Sternenwinkel 0 ist Mittag (Spielzeit 6000), je 15 Grad eine Stunde
        return Math.floorMod(12 + Math.round(this.hour / 15.0f), 24);
    }

    // =====================================================================================
    // Wo am Himmel
    // =====================================================================================

    /** Die Mitte am Himmel, wie die Sterne von Minecraft liegen, bevor sie sich drehen (Einheitsvektor). */
    public Vector3f center() {
        float tilt = this.tilt * Mth.DEG_TO_RAD;
        return new Vector3f(Mth.sin(tilt), Mth.cos(tilt), 0.0f).rotateX(-this.hour * Mth.DEG_TO_RAD);
    }

    /** Die Richtung eines Sterns ({@code index}) – wie {@link #center()}, um seinen Platz im Bild versetzt. */
    public Vector3f star(int index) {
        return offset(this.stars[index][0], this.stars[index][1]);
    }

    /** Ein Punkt im Bild ({@code x}, {@code y} in Grad um die Mitte) als Richtung am Himmel. */
    public Vector3f offset(float x, float y) {
        Vector3f center = this.center();
        // „oben“ im Bild zeigt zur Drehachse (nach Norden), „rechts“ steht senkrecht darauf – so, wie man es von unten sieht (nicht
        // gespiegelt: rechts × oben zeigt zum Betrachter)
        Vector3f axis = new Vector3f(-1.0f, 0.0f, 0.0f);
        Vector3f up = new Vector3f(axis).sub(new Vector3f(center).mul(axis.dot(center))).normalize();
        Vector3f right = new Vector3f(center).cross(up).normalize();
        return new Vector3f(center).add(right.mul((float) Math.tan(x * Mth.DEG_TO_RAD))).add(up.mul((float) Math.tan(y * Mth.DEG_TO_RAD)))
                .normalize();
    }

    /** Eine Richtung am Himmel, wie sie bei diesem Sternenwinkel (Grad) wirklich liegt (Welt; y nach oben). */
    public static Vector3f sky(Vector3f local, float starAngle) {
        return new Vector3f(local).rotateX(starAngle * Mth.DEG_TO_RAD).rotateY(-Mth.HALF_PI);
    }
}
