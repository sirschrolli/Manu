package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Die Bewegungen eines Herrschers (seit 2.0), wie sie in {@code assets/kingdomsatwar/ruler/<name>.moves} stehen: für jedes Bild (zwei je
 * Tick) die Lage aller gesteuerten Knochen. Ausgerechnet werden sie in tools/entitygen/rulers (dort beschreibt man, wo die Waffe ist und
 * wohin sie zeigt; Schultern, Ellbogen, Knie ergeben sich daraus) – hier wird nur noch abgespielt und gemischt.
 *
 * <p>Eine Haltung ist ein Feld aus Zahlen: je Knochen eine Drehung (Quaternion x, y, z, w), dahinter je beweglichem Knochen ein Versatz
 * (x, y, z in Modelleinheiten).
 */
public final class RulerMotion {
    /** Bilder je Tick. */
    public static final int RATE = 2;
    private static final int MAGIC = 0x4B524C32;
    private static final Map<String, RulerMotion> LOADED = new ConcurrentHashMap<>();

    /** Ein gesteuerter Knochen: sein Elternknochen (−1: keiner), sein Drehpunkt darin und die Nummer seines Versatzes (−1: keiner). */
    public record Bone(String name, int parent, float x, float y, float z, int moved) {}

    /** Eine Leuchtspur: der Knochen der Waffe, Anfang und Spitze der Klinge darin, und in welchen Phasen es sie gibt (Bits). */
    public record Trail(int bone, float ax, float ay, float az, float bx, float by, float bz, int phases) {}

    /** Ein Glied einer wehenden Kette: Drehpunkt, Ruhedrehung (Grad), Länge. */
    public record Link(String bone, float x, float y, float z, float rx, float ry, float rz, float length) {}

    /** Etwas, das weht: Umhang, Haar, Bart. Grenzen der Glieder in Grad. */
    public record Chain(int parent, int phases, Link[] links, float pitchLo, float pitchHi, float rollLo, float rollHi, float stiff, float drag,
            float gravity, float wind) {}

    /** Ein Knochen, der von {@code from} bis {@code to} (Ticks) nicht zu sehen ist (eine geworfene Waffe). */
    public record Hide(String bone, float from, float to) {}

    public final Bone[] bones;
    public final int moved;
    /** Was in der zweiten Phase fort ist – und was es nur dann gibt. */
    public final String[] whole;
    public final String[] broken;
    public final Trail[] trails;
    public final Chain[] chains;
    public final Clip[] clips;
    private final Map<String, Integer> index = new HashMap<>();

    private RulerMotion(DataInputStream in) throws IOException {
        if (in.readInt() != MAGIC) {
            throw new IOException("keine Bewegungsdatei");
        }
        // der Spieler bewegt sich zwischen zwei Bildern auf einer Kurve, die anderen auf der Geraden
        boolean curved = in.readUTF().equals("held");
        this.bones = new Bone[in.readUnsignedByte()];
        int moved = 0;
        for (int i = 0; i < this.bones.length; i++) {
            String name = in.readUTF();
            int parent = in.readByte();
            float x = in.readFloat();
            float y = in.readFloat();
            float z = in.readFloat();
            int m = in.readByte();
            moved = Math.max(moved, m + 1);
            this.bones[i] = new Bone(name, parent, x, y, z, m);
        }
        this.moved = moved;
        this.whole = names(in);
        this.broken = names(in);
        this.trails = new Trail[in.readUnsignedByte()];
        for (int i = 0; i < this.trails.length; i++) {
            this.trails[i] = new Trail(in.readUnsignedByte(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(),
                    in.readUnsignedByte());
        }
        this.chains = new Chain[in.readUnsignedByte()];
        for (int i = 0; i < this.chains.length; i++) {
            int parent = in.readUnsignedByte();
            int phases = in.readUnsignedByte();
            Link[] links = new Link[in.readUnsignedByte()];
            for (int k = 0; k < links.length; k++) {
                links[k] = new Link(in.readUTF(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
            }
            this.chains[i] = new Chain(parent, phases, links, in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(),
                    in.readFloat(), in.readFloat());
        }
        // die beweglichen Knochen in der Reihenfolge ihrer Versätze
        this.clips = new Clip[in.readUnsignedShort()];
        for (int i = 0; i < this.clips.length; i++) {
            this.clips[i] = new Clip(in, this.bones.length, this.moved, curved);
            this.index.put(this.clips[i].name, i);
        }
    }

    private static String[] names(DataInputStream in) throws IOException {
        String[] names = new String[in.readUnsignedByte()];
        for (int i = 0; i < names.length; i++) {
            names[i] = in.readUTF();
        }
        return names;
    }

    /** Die Bewegungen des Herrschers {@code ruler} (harald, morwen, kasimir, ansgar …). */
    public static RulerMotion of(String ruler) {
        return at("ruler/" + ruler);
    }

    /** Eine Datei mit Bewegungen unter assets/kingdomsatwar, ohne Endung (die Zombies: „zombie/zombie“). */
    public static RulerMotion at(String file) {
        return LOADED.computeIfAbsent(file, name -> {
            String path = "/assets/kingdomsatwar/" + name + ".moves";
            try (InputStream raw = RulerMotion.class.getResourceAsStream(path)) {
                if (raw == null) {
                    throw new IOException("fehlt: " + path);
                }
                return new RulerMotion(new DataInputStream(new BufferedInputStream(raw, 1 << 16)));
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        });
    }

    /** So viele Zahlen hat eine Haltung. */
    public int size() {
        return this.bones.length * 4 + this.moved * 3;
    }

    public @Nullable Clip clip(int number) {
        return number >= 0 && number < this.clips.length ? this.clips[number] : null;
    }

    /** Die Nummer der Bewegung {@code name} (−1: gibt es nicht). */
    public int number(String name) {
        return this.index.getOrDefault(name, -1);
    }

    public @Nullable Clip clip(String name) {
        Integer i = this.index.get(name);
        return i == null ? null : this.clips[i];
    }

    /** Die Bewegung {@code name}; fehlt sie, die Ersatzbewegung. */
    public Clip clip(String name, String instead) {
        Clip clip = this.clip(name);
        if (clip == null) {
            clip = this.clip(instead);
        }
        return clip != null ? clip : this.clips[0];
    }

    /** Eine Bewegung: Drehungen und Versätze aller Bilder (steht ein Knochen still, nur ein Eintrag). */
    public static final class Clip {
        public final String name;
        public final float ticks;
        public final boolean loop;
        /** Blöcke je Doppelschritt (Gangarten). */
        public final float stride;
        public final int frames;
        public final Hide[] hides;
        private final short[][] turns;
        private final short[][] moves;
        private final boolean curved;

        private Clip(DataInputStream in, int bones, int moved, boolean curved) throws IOException {
            this.curved = curved;
            this.name = in.readUTF();
            this.ticks = in.readFloat();
            this.loop = in.readByte() != 0;
            this.stride = in.readFloat();
            this.frames = in.readUnsignedShort();
            this.hides = new Hide[in.readUnsignedByte()];
            for (int i = 0; i < this.hides.length; i++) {
                this.hides[i] = new Hide(in.readUTF(), in.readFloat(), in.readFloat());
            }
            this.turns = tracks(in, bones, 4);
            this.moves = tracks(in, moved, 3);
        }

        private short[][] tracks(DataInputStream in, int count, int width) throws IOException {
            short[][] tracks = new short[count][];
            for (int b = 0; b < count; b++) {
                short[] track = new short[(in.readByte() == 0 ? 1 : this.frames) * width];
                for (int i = 0; i < track.length; i++) {
                    track[i] = in.readShort();
                }
                tracks[b] = track;
            }
            return tracks;
        }

        /** Die Haltung zum Zeitpunkt {@code t} (Ticks; Schleifen beginnen von vorn, sonst bleibt die letzte stehen). */
        public void sample(float t, float[] out) {
            float f = t * RATE;
            int i;
            int j;
            if (this.loop) {
                f = Mth.positiveModulo(f, (float) this.frames);
                i = Math.min((int) f, this.frames - 1);
                j = (i + 1) % this.frames;
            } else {
                f = Mth.clamp(f, 0.0f, this.frames - 1.0f);
                i = Math.min((int) f, this.frames - 1);
                j = Math.min(i + 1, this.frames - 1);
            }
            float k = f - i;
            if (this.curved && k > 1.0e-3f) {
                this.curve(i, j, k, out);
                return;
            }
            int o = 0;
            for (short[] track : this.turns) {
                if (track.length == 4) {
                    for (int c = 0; c < 4; c++) {
                        out[o + c] = track[c] / 32767.0f;
                    }
                } else {
                    int a = i * 4;
                    int b = j * 4;
                    float dot = 0.0f;
                    for (int c = 0; c < 4; c++) {
                        dot += (float) track[a + c] * track[b + c];
                    }
                    float s = dot < 0.0f ? -k : k;
                    for (int c = 0; c < 4; c++) {
                        out[o + c] = (track[a + c] * (1.0f - k) + track[b + c] * s) / 32767.0f;
                    }
                }
                normalize(out, o);
                o += 4;
            }
            for (short[] track : this.moves) {
                if (track.length == 3) {
                    for (int c = 0; c < 3; c++) {
                        out[o + c] = track[c] / 512.0f;
                    }
                } else {
                    for (int c = 0; c < 3; c++) {
                        out[o + c] = Mth.lerp(k, track[i * 3 + c], track[j * 3 + c]) / 512.0f;
                    }
                }
                o += 3;
            }
        }

        /**
         * Wie {@link #sample}, aber auf einer weichen Kurve durch die Bilder davor und danach (Catmull-Rom): Auch bei 144 Bildern je Sekunde ändert sich das Tempo
         * nie sprunghaft.
         */
        private void curve(int i, int j, float k, float[] out) {
            int before = i > 0 ? i - 1 : this.loop ? this.frames - 1 : i;
            int after = j + 1 < this.frames ? j + 1 : this.loop ? 0 : j;
            float kk = k * k;
            float kkk = kk * k;
            float w0 = -0.5f * kkk + kk - 0.5f * k;
            float w1 = 1.5f * kkk - 2.5f * kk + 1.0f;
            float w2 = -1.5f * kkk + 2.0f * kk + 0.5f * k;
            float w3 = 0.5f * kkk - 0.5f * kk;
            int o = 0;
            for (short[] track : this.turns) {
                if (track.length == 4) {
                    for (int c = 0; c < 4; c++) {
                        out[o + c] = track[c] / 32767.0f;
                    }
                } else {
                    float s0 = dot(track, before * 4, i * 4) < 0.0f ? -w0 : w0;
                    boolean turned = dot(track, i * 4, j * 4) < 0.0f;
                    float s2 = turned ? -w2 : w2;
                    float s3 = dot(track, j * 4, after * 4) < 0.0f == turned ? w3 : -w3;
                    for (int c = 0; c < 4; c++) {
                        out[o + c] = (track[before * 4 + c] * s0 + track[i * 4 + c] * w1 + track[j * 4 + c] * s2 + track[after * 4 + c] * s3) / 32767.0f;
                    }
                }
                normalize(out, o);
                o += 4;
            }
            for (short[] track : this.moves) {
                for (int c = 0; c < 3; c++) {
                    out[o + c] = track.length == 3 ? track[c] / 512.0f
                            : (track[before * 3 + c] * w0 + track[i * 3 + c] * w1 + track[j * 3 + c] * w2 + track[after * 3 + c] * w3) / 512.0f;
                }
                o += 3;
            }
        }

        private static float dot(short[] track, int a, int b) {
            return (float) track[a] * track[b] + (float) track[a + 1] * track[b + 1] + (float) track[a + 2] * track[b + 2] + (float) track[a + 3] * track[b + 3];
        }

        /**
         * Für Teile, die sonst nie zu sehen sind (ein gespannter Bogen, ein Horn an den Lippen): Zeigt die Bewegung den Knochen zum Zeitpunkt
         * {@code t}? In der Datei steht vor seinem Namen ein „+“.
         */
        public boolean shows(String bone, float t) {
            for (Hide hide : this.hides) {
                if (hide.bone.length() == bone.length() + 1 && hide.bone.charAt(0) == '+' && hide.bone.endsWith(bone) && t >= hide.from && t < hide.to) {
                    return true;
                }
            }
            return false;
        }

        /** Sagt die Bewegung überhaupt etwas über solche Teile, deren Name so beginnt? */
        public boolean tells(String prefix) {
            for (Hide hide : this.hides) {
                if (hide.bone.charAt(0) == '+' && hide.bone.startsWith(prefix, 1)) {
                    return true;
                }
            }
            return false;
        }

        /** Ist der Knochen zum Zeitpunkt {@code t} verborgen? */
        public boolean hides(String bone, float t) {
            for (Hide hide : this.hides) {
                if (hide.bone.equals(bone) && t >= hide.from && t < hide.to) {
                    return true;
                }
            }
            return false;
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

    /** Mischt {@code b} mit dem Gewicht {@code k} in {@code a} hinein (Knochen {@code from} bis {@code to} – mit ihren Versätzen). */
    public void mix(float[] a, float[] b, float k, int from, int to) {
        if (k <= 0.0f) {
            return;
        }
        for (int i = from; i < to; i++) {
            int o = i * 4;
            float dot = a[o] * b[o] + a[o + 1] * b[o + 1] + a[o + 2] * b[o + 2] + a[o + 3] * b[o + 3];
            float s = dot < 0.0f ? -k : k;
            for (int c = 0; c < 4; c++) {
                a[o + c] = a[o + c] * (1.0f - k) + b[o + c] * s;
            }
            normalize(a, o);
            int m = this.bones[i].moved();
            if (m >= 0) {
                int q = this.bones.length * 4 + m * 3;
                for (int c = 0; c < 3; c++) {
                    a[q + c] = Mth.lerp(k, a[q + c], b[q + c]);
                }
            }
        }
    }

    public void mix(float[] a, float[] b, float k) {
        this.mix(a, b, k, 0, this.bones.length);
    }

    /** Die Nummer eines gesteuerten Knochens (−1: gibt es nicht). */
    public int bone(String name) {
        for (int i = 0; i < this.bones.length; i++) {
            if (this.bones[i].name().equals(name)) {
                return i;
            }
        }
        return -1;
    }
}
