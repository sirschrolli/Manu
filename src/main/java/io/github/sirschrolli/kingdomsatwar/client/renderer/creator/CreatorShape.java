package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ein geformtes Ding aus vielen kleinen Vierecken an festen Knochen (seit 2.0), wie es in {@code assets/kingdomsatwar/creator/<name>.mesh} steht: Schrolli der
 * Schöpfer selbst (180 Knochen, gut vierzehntausend Vierecke), seine Hände aus Licht, die riesige Weltkugel. Geformt werden sie in tools/entitygen/rulers
 * (schrolli.py, schoepfer_dinge.py).
 *
 * <p>Ein Viereck sind {@value #STEP} Zahlen: eine Ecke (x, y, z), seine beiden Kanten (je x, y, z), wohin es schaut (x, y, z) und sein Ausschnitt im Bild (u0, v0,
 * u1, v1) – alles in Modelleinheiten und fest an seinem Knochen. Je Knochen stehen die größten zuerst: In der Ferne fallen die kleinsten weg.
 */
public final class CreatorShape {
    public static final int STEP = 16;
    private static final int MAGIC = 0x4B534348;
    private static final Map<String, CreatorShape> LOADED = new ConcurrentHashMap<>();

    /** Ein Knochen: sein Elternknochen (−1: keiner), sein Drehpunkt darin, seine Ruhedrehung und seine Vierecke. */
    public record Bone(String name, int parent, float x, float y, float z, float qx, float qy, float qz, float qw, int first, int count) {}

    public final Bone[] bones;
    public final float[] quads;
    /** Wie groß ein Viereck ist (Modelleinheiten). */
    public final float[] size;
    /** In welchen Gestalten es leuchtet (Bits 1, 2, 4). */
    public final byte[] glow;
    private final Map<String, Integer> index = new HashMap<>();

    private CreatorShape(DataInputStream in) throws IOException {
        if (in.readInt() != MAGIC) {
            throw new IOException("kein Leib");
        }
        this.bones = new Bone[in.readUnsignedShort()];
        for (int i = 0; i < this.bones.length; i++) {
            this.bones[i] = new Bone(in.readUTF(), in.readShort(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(),
                    in.readFloat(), in.readInt(), in.readInt());
            this.index.put(this.bones[i].name(), i);
        }
        float width = in.readUnsignedShort();
        float height = in.readUnsignedShort();
        int n = in.readInt();
        this.quads = new float[n * STEP];
        this.size = new float[n];
        this.glow = new byte[n];
        for (int i = 0; i < n; i++) {
            int o = i * STEP;
            for (int k = 0; k < 9; k++) {
                this.quads[o + k] = in.readShort() / 256.0f;
            }
            for (int k = 9; k < 12; k++) {
                this.quads[o + k] = in.readShort() / 32767.0f;
            }
            int u0 = in.readUnsignedShort();
            int v0 = in.readUnsignedShort();
            int u1 = in.readUnsignedShort();
            int v1 = in.readUnsignedShort();
            // (ein Hauch nach innen, damit kein Nachbar durchscheint)
            this.quads[o + 12] = (u0 + (u0 < u1 ? 0.02f : -0.02f)) / width;
            this.quads[o + 13] = (v0 + (v0 < v1 ? 0.02f : -0.02f)) / height;
            this.quads[o + 14] = (u1 + (u0 < u1 ? -0.02f : 0.02f)) / width;
            this.quads[o + 15] = (v1 + (v0 < v1 ? -0.02f : 0.02f)) / height;
            this.size[i] = in.readShort() / 256.0f;
            this.glow[i] = in.readByte();
        }
    }

    public static CreatorShape of(String name) {
        return LOADED.computeIfAbsent(name, key -> {
            String path = "/assets/kingdomsatwar/creator/" + key + ".mesh";
            try (InputStream raw = CreatorShape.class.getResourceAsStream(path)) {
                if (raw == null) {
                    throw new IOException("fehlt: " + path);
                }
                return new CreatorShape(new DataInputStream(new BufferedInputStream(raw, 1 << 16)));
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        });
    }

    /** Die Nummer eines Knochens (−1: gibt es nicht). */
    public int bone(String name) {
        return this.index.getOrDefault(name, -1);
    }

    /** Wie weit ein Knochen nach unten reicht (Modelleinheiten) – bei einer Feder ihre Länge. */
    float reach(int bone) {
        Bone b = this.bones[bone];
        float far = 0.0f;
        for (int i = b.first(); i < b.first() + b.count(); i++) {
            int o = i * STEP;
            far = Math.max(far, this.quads[o + 1] + Math.max(0.0f, this.quads[o + 4]) + Math.max(0.0f, this.quads[o + 7]));
        }
        return far;
    }

    /** So viele Vierecke eines Knochens sind mindestens so groß. */
    int larger(Bone bone, float smallest) {
        int lo = bone.first();
        int hi = bone.first() + bone.count();
        if (bone.count() == 0 || this.size[hi - 1] >= smallest) {
            return bone.count();
        }
        while (lo < hi) {
            int mid = lo + hi >>> 1;
            if (this.size[mid] >= smallest) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo - bone.first();
    }
}
