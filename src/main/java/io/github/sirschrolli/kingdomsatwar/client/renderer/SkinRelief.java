package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * 3D-Häute (seit 2.0): Die zweite Hautschicht der Soldaten, Banditen und Piraten – Helm, Kragen, Gürtel, Rüstung – ist aus der Nähe nicht
 * mehr aufgemalt, sondern steht hervor. Wie weit, sagt der Stoff: Eisen liegt über Leder, Leder über Tuch, Goldbeschläge ganz oben, Fugen
 * tief. Aus der Haut errechnet und gemerkt (gleich hohe Bildpunkte werden zu einer Fläche zusammengefasst); in der Ferne bleibt es bei der
 * flachen Schicht.
 */
public final class SkinRelief {
    /** So viele Häute werden gemerkt. */
    private static final int MAX = 160;
    private static final float[] NONE = {};

    /** Ein Glied: wo seine zweite Schicht im Bild liegt, wo die erste, Maße, Ecke, und wie weit das Relief höchstens hervorsteht (Modelleinheiten). */
    public enum Limb {
        HEAD(32, 0, 0, 0, 8, 8, 8, -4.0f, -8.0f, -4.0f, 1.0f),
        BODY(16, 32, 16, 16, 8, 12, 4, -4.0f, 0.0f, -2.0f, 0.86f),
        RIGHT_ARM(40, 32, 40, 16, 4, 12, 4, -3.0f, -2.0f, -2.0f, 0.74f),
        LEFT_ARM(48, 48, 32, 48, 4, 12, 4, -1.0f, -2.0f, -2.0f, 0.74f),
        RIGHT_LEG(0, 32, 0, 16, 4, 12, 4, -2.0f, 0.0f, -2.0f, 0.66f),
        LEFT_LEG(0, 48, 16, 48, 4, 12, 4, -2.0f, 0.0f, -2.0f, 0.66f);

        final int u;
        final int v;
        final int baseU;
        final int baseV;
        final int w;
        final int h;
        final int d;
        final float x;
        final float y;
        final float z;
        final float out;

        Limb(int u, int v, int baseU, int baseV, int w, int h, int d, float x, float y, float z, float out) {
            this.u = u;
            this.v = v;
            this.baseU = baseU;
            this.baseV = baseV;
            this.w = w;
            this.h = h;
            this.d = d;
            this.x = x;
            this.y = y;
            this.z = z;
            this.out = out;
        }
    }

    /** Eine Haut als Relief – oder ein Abzeichen, das über allem liegt ({@code sash}: steht im Bild an der Stelle der ersten Schicht). */
    private record Key(Identifier texture, boolean sash) {}

    private static final Map<Key, Map<Limb, float[]>> KNOWN = new LinkedHashMap<>(64, 0.75f, true);

    private SkinRelief() {}

    /** Das Relief eines Glieds: je Ecke x, y, z (Blöcke), u, v, Normale – vier Ecken je Fläche. Leer: Nichts steht hervor. */
    public static float[] of(Identifier texture, Limb limb, boolean sash) {
        return known(new Key(texture, sash)).getOrDefault(limb, NONE);
    }

    /** Gibt es für diese Haut ein Relief? */
    public static boolean has(Identifier texture) {
        return !known(new Key(texture, false)).isEmpty();
    }

    /** Alles vergessen (neue Ressourcen). */
    public static void clear() {
        KNOWN.clear();
    }

    private static Map<Limb, float[]> known(Key key) {
        Map<Limb, float[]> known = KNOWN.get(key);
        if (known == null) {
            known = build(key);
            KNOWN.put(key, known);
            if (KNOWN.size() > MAX) {
                KNOWN.remove(KNOWN.keySet().iterator().next());
            }
        }
        return known;
    }

    private static Map<Limb, float[]> build(Key key) {
        Resource resource = Minecraft.getInstance().getResourceManager().getResource(key.texture).orElse(null);
        if (resource == null) {
            return Map.of();
        }
        try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
            return build(image, key.sash);
        } catch (IOException error) {
            return Map.of();
        }
    }

    /** (für Tests ohne Spiel) */
    static Map<Limb, float[]> build(NativeImage image, boolean sash) {
        Map<Limb, float[]> out = new EnumMap<>(Limb.class);
        for (Limb limb : Limb.values()) {
            float[] mesh = new Builder(image, limb, sash).build();
            if (mesh.length > 0) {
                out.put(limb, mesh);
            }
        }
        return out;
    }

    /** Wie hoch ein Bildpunkt dieser Farbe steht (0 bis 1): Gold über Eisen über Leder über Tuch, Fugen tief. */
    static float height(int argb) {
        float r = (argb >> 16 & 255) / 255.0f;
        float g = (argb >> 8 & 255) / 255.0f;
        float b = (argb & 255) / 255.0f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float light = (max + min) * 0.5f;
        float vivid = max <= 0.0f ? 0.0f : (max - min) / max;
        if (light < 0.14f) {
            return 0.4f;
        }
        if (vivid < 0.2f) {
            return light > 0.6f ? 0.9f : light > 0.36f ? 0.8f : 0.6f;
        }
        boolean warm = r > g && g >= b;
        float hue = max == min ? 0.0f : (g - min) / (max - min);
        if (warm && hue > 0.5f && light > 0.42f && vivid > 0.4f) {
            return 1.0f;
        }
        if (warm && hue > 0.25f && light < 0.45f) {
            return 0.7f;
        }
        return light > 0.4f ? 0.6f : 0.5f;
    }

    /** Eine der sechs Seiten: Ursprung, wohin u und v im Raum zeigen, wohin sie blickt, und wie hoch jeder ihrer Bildpunkte steht. */
    private static final class Side {
        final int u;
        final int v;
        final int cols;
        final int rows;
        final float[] at;
        final float[] right;
        final float[] down;
        final float[] out;
        final float[][] high;

        Side(int u, int v, int cols, int rows, float[] at, float[] right, float[] down, float[] out) {
            this.u = u;
            this.v = v;
            this.cols = cols;
            this.rows = rows;
            this.at = at;
            this.right = right;
            this.down = down;
            this.out = out;
            this.high = new float[rows][cols];
        }

        float[] point(float a, float b, float c) {
            float[] p = new float[3];
            for (int k = 0; k < 3; k++) {
                p[k] = this.at[k] + this.right[k] * a + this.down[k] * b + this.out[k] * c;
            }
            return p;
        }

        float high(int i, int j) {
            return i < 0 || j < 0 || i >= this.cols || j >= this.rows ? 0.0f : this.high[j][i];
        }
    }

    /** Baut ein Glied: gleich hohe Bildpunkte als eine Fläche, dazwischen Wände, an den Kanten des Glieds schließen die Seiten aneinander. */
    private static final class Builder {
        private final NativeImage image;
        private final int scale;
        private final Side[] sides;
        private float[] data = new float[32 * 128];
        private int size;

        Builder(NativeImage image, Limb l, boolean sash) {
            this.image = image;
            this.scale = Math.max(1, image.getHeight() / 64);
            int u = sash ? l.baseU : l.u;
            int v = sash ? l.baseV : l.v;
            // Reihenfolge und Richtungen wie bei den Seiten eines ModelPart-Würfels
            this.sides = new Side[] {
                    this.side(u + l.d, v + l.d, l.w, l.h, vec(l.x, l.y, l.z), vec(1, 0, 0), vec(0, 1, 0), vec(0, 0, -1)),
                    this.side(u + l.d + l.w + l.d, v + l.d, l.w, l.h, vec(l.x + l.w, l.y, l.z + l.d), vec(-1, 0, 0), vec(0, 1, 0), vec(0, 0, 1)),
                    this.side(u, v + l.d, l.d, l.h, vec(l.x, l.y, l.z + l.d), vec(0, 0, -1), vec(0, 1, 0), vec(-1, 0, 0)),
                    this.side(u + l.d + l.w, v + l.d, l.d, l.h, vec(l.x + l.w, l.y, l.z), vec(0, 0, 1), vec(0, 1, 0), vec(1, 0, 0)),
                    this.side(u + l.d, v, l.w, l.d, vec(l.x, l.y, l.z + l.d), vec(1, 0, 0), vec(0, 0, -1), vec(0, -1, 0)),
                    this.side(u + l.d + l.w, v, l.w, l.d, vec(l.x, l.y + l.h, l.z + l.d), vec(1, 0, 0), vec(0, 0, -1), vec(0, 1, 0))};
            for (Side side : this.sides) {
                for (int j = 0; j < side.rows; j++) {
                    for (int i = 0; i < side.cols; i++) {
                        int x = side.u + i;
                        int y = side.v + j;
                        if (x < image.getWidth() && y < image.getHeight()) {
                            int argb = image.getPixel(x, y);
                            side.high[j][i] = argb >>> 24 <= 100 ? 0.0f : (sash ? 1.22f : height(argb)) * l.out;
                        }
                    }
                }
            }
        }

        private static float[] vec(float x, float y, float z) {
            return new float[] {x, y, z};
        }

        private Side side(int u, int v, int w, int h, float[] at, float[] right, float[] down, float[] out) {
            int s = this.scale;
            return new Side(u * s, v * s, w * s, h * s, at, scaled(right), scaled(down), out);
        }

        private float[] scaled(float[] v) {
            return vec(v[0] / this.scale, v[1] / this.scale, v[2] / this.scale);
        }

        float[] build() {
            for (Side side : this.sides) {
                this.tops(side);
                this.walls(side);
            }
            return Arrays.copyOf(this.data, this.size);
        }

        /** Die Höhe auf der Nachbarseite, wo dieser Randpunkt an sie stößt ({@code di}/{@code dj}: über welche Kante). */
        private float across(Side side, int i, int j, int di, int dj) {
            float s = this.scale;
            float[] to = new float[3];
            for (int k = 0; k < 3; k++) {
                to[k] = Math.round((side.right[k] * di + side.down[k] * dj) * s);
            }
            float[] p = side.point(i + 0.5f + di * 0.5f, j + 0.5f + dj * 0.5f, 0.0f);
            for (Side other : this.sides) {
                if (other.out[0] == to[0] && other.out[1] == to[1] && other.out[2] == to[2]) {
                    float a = 0.0f;
                    float b = 0.0f;
                    for (int k = 0; k < 3; k++) {
                        a += (p[k] - other.at[k]) * other.right[k] * s * s;
                        b += (p[k] - other.at[k]) * other.down[k] * s * s;
                    }
                    int x = Math.min(other.cols - 1, Math.max(0, (int) Math.floor(a)));
                    int y = Math.min(other.rows - 1, Math.max(0, (int) Math.floor(b)));
                    return other.high[y][x];
                }
            }
            return 0.0f;
        }

        /** Die Deckflächen: möglichst große Rechtecke gleicher Höhe. */
        private void tops(Side side) {
            boolean[][] done = new boolean[side.rows][side.cols];
            for (int j = 0; j < side.rows; j++) {
                for (int i = 0; i < side.cols; i++) {
                    float h = side.high[j][i];
                    if (h <= 0.0f || done[j][i]) {
                        continue;
                    }
                    int w = 1;
                    while (i + w < side.cols && !done[j][i + w] && side.high[j][i + w] == h) {
                        w++;
                    }
                    int t = 1;
                    grow:
                    while (j + t < side.rows) {
                        for (int k = 0; k < w; k++) {
                            if (done[j + t][i + k] || side.high[j + t][i + k] != h) {
                                break grow;
                            }
                        }
                        t++;
                    }
                    for (int b = 0; b < t; b++) {
                        Arrays.fill(done[j + b], i, i + w, true);
                    }
                    this.flat(side, i, j, i + w, j + t, i, j, i + w, j + t, h);
                }
            }
        }

        /** Eine Fläche in Höhe {@code h}: von (a0, b0) bis (a1, b1), das Bild von (i0, j0) bis (i1, j1). */
        private void flat(Side side, float a0, float b0, float a1, float b1, int i0, int j0, int i1, int j1, float h) {
            this.quad(side.point(a1, b0, h), side.point(a0, b0, h), side.point(a0, b1, h), side.point(a1, b1, h), side.u + i0, side.v + j0, side.u + i1, side.v + j1, side.out);
        }

        private void walls(Side side) {
            float s = this.scale;
            float[] left = vec(-side.right[0] * s, -side.right[1] * s, -side.right[2] * s);
            float[] right = vec(side.right[0] * s, side.right[1] * s, side.right[2] * s);
            float[] up = vec(-side.down[0] * s, -side.down[1] * s, -side.down[2] * s);
            float[] down = vec(side.down[0] * s, side.down[1] * s, side.down[2] * s);
            for (int j = 0; j < side.rows; j++) {
                for (int i = 0; i < side.cols; i++) {
                    float h = side.high[j][i];
                    if (h <= 0.0f) {
                        continue;
                    }
                    int u = side.u + i;
                    int v = side.v + j;
                    // an der Kante des Glieds: Der Bildpunkt reicht so weit hinaus, wie er hoch ist, wenn auf der anderen Seite auch etwas steht
                    float el = 0.0f;
                    float er = 0.0f;
                    float et = 0.0f;
                    float eb = 0.0f;
                    boolean wl = i > 0 && side.high(i - 1, j) < h;
                    boolean wr = i < side.cols - 1 && side.high(i + 1, j) < h;
                    boolean wt = j > 0 && side.high(i, j - 1) < h;
                    boolean wb = j < side.rows - 1 && side.high(i, j + 1) < h;
                    if (i == 0) {
                        float o = this.across(side, i, j, -1, 0);
                        el = o > 0.0f ? h * s : 0.0f;
                        wl = o < h;
                    }
                    if (i == side.cols - 1) {
                        float o = this.across(side, i, j, 1, 0);
                        er = o > 0.0f ? h * s : 0.0f;
                        wr = o < h;
                    }
                    if (j == 0) {
                        float o = this.across(side, i, j, 0, -1);
                        et = o > 0.0f ? h * s : 0.0f;
                        wt = o < h;
                    }
                    if (j == side.rows - 1) {
                        float o = this.across(side, i, j, 0, 1);
                        eb = o > 0.0f ? h * s : 0.0f;
                        wb = o < h;
                    }
                    float a0 = i - el;
                    float a1 = i + 1 + er;
                    float b0 = j - et;
                    float b1 = j + 1 + eb;
                    if (el > 0.0f) {
                        this.flat(side, a0, b0, i, b1, i, j, i + 1, j + 1, h);
                    }
                    if (er > 0.0f) {
                        this.flat(side, i + 1, b0, a1, b1, i, j, i + 1, j + 1, h);
                    }
                    if (et > 0.0f) {
                        this.flat(side, i, b0, i + 1, j, i, j, i + 1, j + 1, h);
                    }
                    if (eb > 0.0f) {
                        this.flat(side, i, j + 1, i + 1, b1, i, j, i + 1, j + 1, h);
                    }
                    if (wl) {
                        float low = i > 0 ? side.high(i - 1, j) : 0.0f;
                        this.quad(side.point(a0, b0, h), side.point(a0, b0, low), side.point(a0, b1, low), side.point(a0, b1, h), u, v, u + 1, v + 1, left);
                    }
                    if (wr) {
                        float low = i < side.cols - 1 ? side.high(i + 1, j) : 0.0f;
                        this.quad(side.point(a1, b0, low), side.point(a1, b0, h), side.point(a1, b1, h), side.point(a1, b1, low), u, v, u + 1, v + 1, right);
                    }
                    if (wt) {
                        float low = j > 0 ? side.high(i, j - 1) : 0.0f;
                        this.quad(side.point(a1, b0, low), side.point(a0, b0, low), side.point(a0, b0, h), side.point(a1, b0, h), u, v, u + 1, v + 1, up);
                    }
                    if (wb) {
                        float low = j < side.rows - 1 ? side.high(i, j + 1) : 0.0f;
                        this.quad(side.point(a1, b1, h), side.point(a0, b1, h), side.point(a0, b1, low), side.point(a1, b1, low), u, v, u + 1, v + 1, down);
                    }
                }
            }
        }

        /** Vier Ecken, von außen gesehen: rechts oben, links oben, links unten, rechts unten; dazu der Ausschnitt des Bildes in Bildpunkten. */
        private void quad(float[] a, float[] b, float[] c, float[] d, int u0, int v0, int u1, int v1, float[] normal) {
            if (this.size + 32 > this.data.length) {
                this.data = Arrays.copyOf(this.data, this.data.length * 2);
            }
            float w = this.image.getWidth();
            float h = this.image.getHeight();
            float left = (u0 + 0.04f) / w;
            float right = (u1 - 0.04f) / w;
            float top = (v0 + 0.04f) / h;
            float bottom = (v1 - 0.04f) / h;
            this.vertex(a, right, top, normal);
            this.vertex(b, left, top, normal);
            this.vertex(c, left, bottom, normal);
            this.vertex(d, right, bottom, normal);
        }

        private void vertex(float[] p, float u, float v, float[] n) {
            this.data[this.size++] = p[0] / 16.0f;
            this.data[this.size++] = p[1] / 16.0f;
            this.data[this.size++] = p[2] / 16.0f;
            this.data[this.size++] = u;
            this.data[this.size++] = v;
            this.data[this.size++] = n[0];
            this.data[this.size++] = n[1];
            this.data[this.size++] = n[2];
        }
    }
}
