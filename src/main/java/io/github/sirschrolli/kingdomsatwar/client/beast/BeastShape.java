package io.github.sirschrolli.kingdomsatwar.client.beast;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Ein geformtes Wesen (seit 2.0): seine Knochen, seine Vierecke in mehreren Feinheiten und alle seine Bewegungen, wie sie in
 * {@code assets/kingdomsatwar/beast/<name>.beast} stehen. Geformt und bewegt werden sie in tools/wesen (dort beschreibt man Kugeln, Kapseln, Kristalle und
 * wohin welcher Fuß tritt); hier wird nur noch gelesen, abgespielt und gemischt.
 *
 * <p>Eine Haltung ist ein Feld aus Zahlen, {@value #STEP} je Knochen: Drehung (Quaternion x, y, z, w), Versatz (x, y, z in Modelleinheiten) und Größe (x, y, z).
 */
public final class BeastShape {
    public static final int STEP = 10;
    private static final int MAGIC = 0x4B425354;
    /** Fassung 2 kennt dazu Beine, die auf ihren Füßen stehen (Spinnen, Echsen), Fassung 3 Flughäute (Drachen). */
    private static final int VERSION = 3;
    private static final float UNIT = 64.0f;
    private static final Map<String, BeastShape> LOADED = new ConcurrentHashMap<>();

    /** Ein Knochen: sein Elternknochen (−1: keiner), sein Drehpunkt darin und – hängt er lose – wie er schwingt. */
    public record Bone(String name, int parent, float x, float y, float z, @Nullable Spring spring) {}

    /** Lose Teile: wie straff, wie träge, wie schwer, und wo (vom Drehpunkt aus) ihr Ende ist. */
    public record Spring(float stiff, float keep, float weight, float x, float y, float z) {}

    /** So viel vom Blick übernimmt dieser Knochen. */
    public record Look(int bone, float yaw, float pitch) {}

    /**
     * Ein Bein aus drei Gliedern, das auf seinem Fuß steht (Spinnen, Echsen): Schenkel, Schiene und Fuß und der gedachte Knochen, der seinen Fußplatz angibt; ihre
     * Längen (Modelleinheiten), wie schräg der Fuß aufsteht (Grad), wie steil das Knie nach oben zeigt (1: ganz). Ein Fühler trägt nicht. Gestellt wird es
     * von {@link LegSolver}.
     */
    public record Leg(int upper, int middle, int lower, int foot, float a, float b, float c, float lean, float pole, boolean feeler, int side) {
        public float reach() {
            return this.a + this.b + this.c;
        }
    }

    /**
     * Die Vierecke einer Feinheit, je Knochen und Seite (−x, +x, −y, +y, −z, +z) hintereinander: Ebene, a, b, Länge in a, Länge in b, u0, v0, u1, v1. {@code glow}
     * hat nur die, an denen etwas leuchtet.
     */
    public record Detail(int width, int height, float[][][] quads, float[][][] glow, int count) {}

    /**
     * Eine Flughaut: Jeder ihrer Punkte hängt an mehreren Knochen, sein Ort ist die Summe aus Drehung · v + w · Drehpunkt über alle ({@code pulls}: je Punkt
     * Knochennummer, v, w …). {@code billow}: wie weit ihn der Wind wölbt (Modelleinheiten); {@code quads}: vier Punkte je Viereck.
     */
    public record Skin(float[] u, float[] v, float[] billow, int[][] bones, float[][] pulls, int[] quads) {}

    public final String name;
    public final Bone[] bones;
    public final Look[] looks;
    public final Leg[] legs;
    public final Detail[] details;
    public final Skin[] skins;
    /** Maße, die der Bewegende braucht (Drachen: Beinlängen und Hüften, siehe tools/wesen/ausgeben.py). */
    public final float[] measures;
    /** Je Knochen: das wievielte Glied welchen Beins er ist (Bein · 3 + Glied; −1: keines). */
    private final int[] limbs;
    private final Map<String, Clip> clips = new HashMap<>();
    private final Map<String, Integer> index = new HashMap<>();
    /** Eigene Bilder (sonst die aus {@code textures/entity/beast}), je Feinheit. */
    private final Identifier @Nullable [] textures;
    private final Identifier @Nullable [] glows;

    /** Dasselbe Wesen – Knochen und Bewegungen –, aber mit anderen Vierecken und Bildern (die Creeper bekommen ihre Haut erst im Spiel, siehe {@link CreeperHide}). */
    BeastShape(BeastShape bare, String name, Detail[] details, Identifier[] textures, Identifier[] glows) {
        this.name = name;
        this.bones = bare.bones;
        this.looks = bare.looks;
        this.legs = bare.legs;
        this.limbs = bare.limbs;
        this.skins = bare.skins;
        this.measures = bare.measures;
        this.details = details;
        this.clips.putAll(bare.clips);
        this.index.putAll(bare.index);
        this.textures = textures;
        this.glows = glows;
    }

    private BeastShape(DataInputStream in) throws IOException {
        this.textures = null;
        this.glows = null;
        int magic = in.readInt();
        int version = in.readUnsignedByte();
        if (magic != MAGIC || version < 1 || version > VERSION) {
            throw new IOException("kein Wesen");
        }
        this.name = in.readUTF();
        this.bones = new Bone[in.readUnsignedByte()];
        for (int i = 0; i < this.bones.length; i++) {
            String bone = in.readUTF();
            int parent = in.readByte();
            float x = in.readFloat();
            float y = in.readFloat();
            float z = in.readFloat();
            Spring spring = in.readBoolean() ? new Spring(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat()) : null;
            this.bones[i] = new Bone(bone, parent, x, y, z, spring);
            this.index.put(bone, i);
        }
        this.looks = new Look[in.readUnsignedByte()];
        for (int i = 0; i < this.looks.length; i++) {
            this.looks[i] = new Look(in.readUnsignedByte(), in.readFloat(), in.readFloat());
        }
        this.legs = new Leg[version < 2 ? 0 : in.readUnsignedByte()];
        this.limbs = new int[this.bones.length];
        java.util.Arrays.fill(this.limbs, -1);
        for (int i = 0; i < this.legs.length; i++) {
            int upper = in.readUnsignedByte();
            int middle = in.readUnsignedByte();
            int lower = in.readUnsignedByte();
            int foot = in.readUnsignedByte();
            float along = this.bones[middle].x();
            this.legs[i] = new Leg(upper, middle, lower, foot, Math.abs(along), Math.abs(this.bones[lower].x()), in.readFloat(), in.readFloat(), in.readFloat(), in.readBoolean(), along < 0.0f ? -1 : 1);
            this.limbs[upper] = i * 3;
            this.limbs[middle] = i * 3 + 1;
            this.limbs[lower] = i * 3 + 2;
        }
        this.details = new Detail[in.readUnsignedByte()];
        for (int i = 0; i < this.details.length; i++) {
            this.details[i] = this.detail(in);
        }
        this.measures = new float[version < 3 ? 0 : in.readUnsignedByte()];
        for (int i = 0; i < this.measures.length; i++) {
            this.measures[i] = in.readFloat();
        }
        this.skins = new Skin[version < 3 ? 0 : in.readUnsignedByte()];
        for (int i = 0; i < this.skins.length; i++) {
            this.skins[i] = skin(in);
        }
        int count = in.readUnsignedShort();
        for (int i = 0; i < count; i++) {
            Clip clip = new Clip(in, this.bones.length);
            this.clips.put(clip.name, clip);
        }
    }

    private static Skin skin(DataInputStream in) throws IOException {
        in.readInt();                                                                  // (Größe des Bilds)
        int n = in.readUnsignedShort();
        float[] u = new float[n];
        float[] v = new float[n];
        float[] billow = new float[n];
        int[][] bones = new int[n][];
        float[][] pulls = new float[n][];
        for (int i = 0; i < n; i++) {
            u[i] = in.readFloat();
            v[i] = in.readFloat();
            billow[i] = in.readFloat();
            bones[i] = new int[in.readUnsignedByte()];
            pulls[i] = new float[bones[i].length * 4];
            for (int k = 0; k < bones[i].length; k++) {
                bones[i][k] = in.readUnsignedByte();
                for (int c = 0; c < 4; c++) {
                    pulls[i][k * 4 + c] = in.readFloat();
                }
            }
        }
        int[] quads = new int[in.readUnsignedShort() * 4];
        for (int i = 0; i < quads.length; i++) {
            quads[i] = in.readUnsignedShort();
        }
        return new Skin(u, v, billow, bones, pulls, quads);
    }

    /** Liest die Vierecke einer Feinheit und ordnet sie nach Seiten. */
    private Detail detail(DataInputStream in) throws IOException {
        int width = in.readUnsignedShort();
        int height = in.readUnsignedShort();
        float[][][] all = new float[this.bones.length][6][];
        float[][][] glow = new float[this.bones.length][6][];
        int total = 0;
        for (int b = 0; b < this.bones.length; b++) {
            int n = in.readUnsignedShort();
            total += n;
            int[] side = new int[n];
            float[][] quad = new float[n][9];
            int[] sizes = new int[6];
            int[] bright = new int[6];
            for (int i = 0; i < n; i++) {
                side[i] = in.readUnsignedByte();
                float[] q = quad[i];
                q[0] = in.readShort() / UNIT / 16.0f;
                float a0 = in.readShort() / UNIT / 16.0f;
                float b0 = in.readShort() / UNIT / 16.0f;
                float a1 = in.readShort() / UNIT / 16.0f;
                float b1 = in.readShort() / UNIT / 16.0f;
                // (a läuft im Bild nach unten, b nach rechts; ein Hauch nach innen, damit kein Nachbar durchscheint)
                float u0 = (in.readUnsignedShort() + 0.02f) / width;
                float v0 = (in.readUnsignedShort() + 0.02f) / height;
                float u1 = (in.readUnsignedShort() - 0.02f) / width;
                float v1 = (in.readUnsignedShort() - 0.02f) / height;
                q[1] = Math.min(a0, a1);
                q[2] = Math.min(b0, b1);
                q[3] = Math.abs(a1 - a0);
                q[4] = Math.abs(b1 - b0);
                q[5] = b0 <= b1 ? u0 : u1;
                q[6] = a0 <= a1 ? v0 : v1;
                q[7] = b0 <= b1 ? u1 : u0;
                q[8] = a0 <= a1 ? v1 : v0;
                sizes[side[i] & 7]++;
                if ((side[i] & 8) != 0) {
                    bright[side[i] & 7]++;
                }
            }
            for (int s = 0; s < 6; s++) {
                float[] out = new float[sizes[s] * 9];
                float[] lit = new float[bright[s] * 9];
                int o = 0;
                int l = 0;
                for (int i = 0; i < n; i++) {
                    if ((side[i] & 7) != s) {
                        continue;
                    }
                    System.arraycopy(quad[i], 0, out, o, 9);
                    o += 9;
                    if ((side[i] & 8) != 0) {
                        System.arraycopy(quad[i], 0, lit, l, 9);
                        l += 9;
                    }
                }
                all[b][s] = out;
                glow[b][s] = lit;
            }
        }
        return new Detail(width, height, all, glow, total);
    }

    /** Das Wesen {@code name}, wie es in der Datei steht („feld_glut“; die Creeper haben dort noch keine Haut: {@link CreeperHide#of}). */
    public static BeastShape of(String name) {
        return LOADED.computeIfAbsent(name, key -> {
            String path = "/assets/kingdomsatwar/beast/" + key + ".beast";
            try (InputStream raw = BeastShape.class.getResourceAsStream(path)) {
                if (raw == null) {
                    throw new IOException("fehlt: " + path);
                }
                return new BeastShape(new DataInputStream(new BufferedInputStream(raw, 1 << 16)));
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        });
    }

    /** Das Bild einer Feinheit. */
    public Identifier texture(int detail) {
        return this.textures != null ? this.textures[detail] : KingdomsAtWar.id("textures/entity/beast/" + this.name + "_" + detail + ".png");
    }

    /** Das Bild der Flughaut ({@code shine}: nur, was daran leuchtet). */
    public Identifier skinTexture(boolean shine) {
        return KingdomsAtWar.id("textures/entity/beast/" + this.name + (shine ? "_haut_glow.png" : "_haut.png"));
    }

    /** Was daran von selbst leuchtet. */
    public Identifier glow(int detail) {
        return this.glows != null ? this.glows[detail] : KingdomsAtWar.id("textures/entity/beast/" + this.name + "_" + detail + "_glow.png");
    }

    public int size() {
        return this.bones.length * STEP;
    }

    /** Das wievielte Glied welchen Beins dieser Knochen ist (Bein · 3 + Glied; −1: keines). */
    int limb(int bone) {
        return this.limbs[bone];
    }

    /** Die Nummer eines Knochens (−1: gibt es nicht). */
    public int bone(String bone) {
        return this.index.getOrDefault(bone, -1);
    }

    public @Nullable Clip clip(String clip) {
        return this.clips.get(clip);
    }

    /** Die Bewegung {@code clip}; fehlt sie, die Ersatzbewegung. */
    public Clip clip(String clip, String instead) {
        Clip found = this.clips.get(clip);
        if (found == null) {
            found = this.clips.get(instead);
        }
        if (found == null) {
            throw new IllegalStateException(this.name + " kennt weder " + clip + " noch " + instead);
        }
        return found;
    }

    /** Eine Haltung, in der nichts bewegt ist. */
    public float[] rest() {
        float[] out = new float[this.size()];
        for (int i = 0; i < out.length; i += STEP) {
            out[i + 3] = 1.0f;
            out[i + 7] = 1.0f;
            out[i + 8] = 1.0f;
            out[i + 9] = 1.0f;
        }
        return out;
    }

    /** Mischt {@code b} mit dem Gewicht {@code k} in {@code a} hinein. */
    public static void mix(float[] a, float[] b, float k) {
        if (k <= 0.0f) {
            return;
        }
        for (int o = 0; o < a.length; o += STEP) {
            float dot = a[o] * b[o] + a[o + 1] * b[o + 1] + a[o + 2] * b[o + 2] + a[o + 3] * b[o + 3];
            float s = dot < 0.0f ? -k : k;
            for (int c = 0; c < 4; c++) {
                a[o + c] = a[o + c] * (1.0f - k) + b[o + c] * s;
            }
            normalize(a, o);
            for (int c = 4; c < STEP; c++) {
                a[o + c] += (b[o + c] - a[o + c]) * k;
            }
        }
    }

    static void normalize(float[] q, int o) {
        float n = Mth.sqrt(q[o] * q[o] + q[o + 1] * q[o + 1] + q[o + 2] * q[o + 2] + q[o + 3] * q[o + 3]);
        if (n > 1.0e-6f) {
            float inv = 1.0f / n;
            q[o] *= inv;
            q[o + 1] *= inv;
            q[o + 2] *= inv;
            q[o + 3] *= inv;
        } else {
            q[o] = q[o + 1] = q[o + 2] = 0.0f;
            q[o + 3] = 1.0f;
        }
    }

    /**
     * Wo jeder Knochen im Modell liegt: seine Matrix (Drehung samt Größe) und sein Drehpunkt, beides im Raum des ganzen Modells.
     *
     * @param frames je Knochen eine Matrix; {@code places}: je Knochen drei Zahlen
     */
    public void forward(float[] pose, Matrix3f[] frames, float[] places) {
        Quaternionf q = new Quaternionf();
        for (int i = 0; i < this.bones.length; i++) {
            Bone b = this.bones[i];
            int o = i * STEP;
            Matrix3f m = frames[i].rotation(q.set(pose[o], pose[o + 1], pose[o + 2], pose[o + 3])).scale(pose[o + 7], pose[o + 8], pose[o + 9]);
            float x = b.x() + pose[o + 4];
            float y = b.y() + pose[o + 5];
            float z = b.z() + pose[o + 6];
            if (b.parent() >= 0) {
                Matrix3f p = frames[b.parent()];
                int k = b.parent() * 3;
                float px = p.m00() * x + p.m10() * y + p.m20() * z + places[k];
                float py = p.m01() * x + p.m11() * y + p.m21() * z + places[k + 1];
                float pz = p.m02() * x + p.m12() * y + p.m22() * z + places[k + 2];
                x = px;
                y = py;
                z = pz;
                m.mulLocal(p);
            }
            places[i * 3] = x;
            places[i * 3 + 1] = y;
            places[i * 3 + 2] = z;
        }
    }

    /** Eine Bewegung: je Knochen Drehung, Versatz und Größe aller Bilder (steht ein Knochen still, nur ein Eintrag – oder gar keiner), dazu wie hell es leuchtet. */
    public static final class Clip {
        public final String name;
        /** Dauer in Ticks. */
        public final float ticks;
        public final boolean loop;
        /** Blöcke je Runde (Gangarten; sonst 0). */
        public final float stride;
        private final int frames;
        private final Map<String, Float> marks = new HashMap<>();
        private final short[] glow;
        private final short[] tight;
        private final short[] @Nullable [] turns;
        private final short[] @Nullable [] moves;
        private final short[] @Nullable [] sizes;

        private Clip(DataInputStream in, int bones) throws IOException {
            this.name = in.readUTF();
            this.ticks = in.readFloat();
            this.loop = in.readBoolean();
            this.stride = in.readFloat();
            this.frames = in.readUnsignedShort();
            int marks = in.readUnsignedByte();
            for (int i = 0; i < marks; i++) {
                String mark = in.readUTF();
                this.marks.put(mark, in.readFloat());
            }
            this.glow = this.track(in, 1);
            this.tight = this.track(in, 1);
            this.turns = new short[bones][];
            this.moves = new short[bones][];
            this.sizes = new short[bones][];
            for (int b = 0; b < bones; b++) {
                int mask = in.readUnsignedByte();
                this.turns[b] = (mask & 1) != 0 ? this.track(in, 4) : null;
                this.moves[b] = (mask & 2) != 0 ? this.track(in, 3) : null;
                this.sizes[b] = (mask & 4) != 0 ? this.track(in, 3) : null;
            }
        }

        private short[] track(DataInputStream in, int width) throws IOException {
            short[] track = new short[(in.readBoolean() ? this.frames : 1) * width];
            for (int i = 0; i < track.length; i++) {
                track[i] = in.readShort();
            }
            return track;
        }

        /** Wann (Tick) etwas darin geschieht; {@code instead}, wenn es diese Marke nicht gibt. */
        public float mark(String mark, float instead) {
            return this.marks.getOrDefault(mark, instead);
        }

        private float frame(float t) {
            if (this.loop) {
                return Mth.positiveModulo(t / this.ticks, 1.0f) * this.frames;
            }
            return Mth.clamp(t / this.ticks, 0.0f, 1.0f) * (this.frames - 1);
        }

        private float scalar(short[] track, float t) {
            if (track.length == 1) {
                return (track[0] & 0xFFFF) / 4096.0f;
            }
            float f = this.frame(t);
            int i = Math.min((int) f, this.frames - 1);
            int j = this.loop ? (i + 1) % this.frames : Math.min(i + 1, this.frames - 1);
            return Mth.lerp(f - i, track[i] & 0xFFFF, track[j] & 0xFFFF) / 4096.0f;
        }

        /** Wie hell es zu dieser Zeit leuchtet (1: wie sonst). */
        public float glow(float t) {
            return this.scalar(this.glow, t);
        }

        /** Wie wenig die losen Teile zu dieser Zeit nachschwingen (0: ganz lose, 1: gar nicht). */
        public float tight(float t) {
            return this.scalar(this.tight, t);
        }

        /** Die Haltung zum Zeitpunkt {@code t} (Ticks; Schleifen beginnen von vorn, sonst bleibt die letzte stehen). */
        public void sample(float t, float[] out) {
            float f = this.frame(t);
            int i = Math.min((int) f, this.frames - 1);
            int j = this.loop ? (i + 1) % this.frames : Math.min(i + 1, this.frames - 1);
            float k = f - i;
            for (int b = 0, o = 0; b < this.turns.length; b++, o += STEP) {
                short[] turn = this.turns[b];
                if (turn == null) {
                    out[o] = out[o + 1] = out[o + 2] = 0.0f;
                    out[o + 3] = 1.0f;
                } else if (turn.length == 4) {
                    for (int c = 0; c < 4; c++) {
                        out[o + c] = turn[c] / 32767.0f;
                    }
                    normalize(out, o);
                } else {
                    int p = i * 4;
                    int q = j * 4;
                    float dot = 0.0f;
                    for (int c = 0; c < 4; c++) {
                        dot += (float) turn[p + c] * turn[q + c];
                    }
                    float s = dot < 0.0f ? -k : k;
                    for (int c = 0; c < 4; c++) {
                        out[o + c] = (turn[p + c] * (1.0f - k) + turn[q + c] * s) / 32767.0f;
                    }
                    normalize(out, o);
                }
                short[] move = this.moves[b];
                if (move == null) {
                    out[o + 4] = out[o + 5] = out[o + 6] = 0.0f;
                } else {
                    int p = move.length == 3 ? 0 : i * 3;
                    int q = move.length == 3 ? 0 : j * 3;
                    for (int c = 0; c < 3; c++) {
                        out[o + 4 + c] = Mth.lerp(k, move[p + c], move[q + c]) / 256.0f;
                    }
                }
                short[] size = this.sizes[b];
                if (size == null) {
                    out[o + 7] = out[o + 8] = out[o + 9] = 1.0f;
                } else {
                    int p = size.length == 3 ? 0 : i * 3;
                    int q = size.length == 3 ? 0 : j * 3;
                    for (int c = 0; c < 3; c++) {
                        out[o + 7 + c] = Mth.lerp(k, size[p + c] & 0xFFFF, size[q + c] & 0xFFFF) / 4096.0f;
                    }
                }
            }
        }
    }
}
