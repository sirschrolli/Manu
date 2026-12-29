package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Zeichnet Kopf und Schultern eines Herrschers der kleineren Reiche für seine Bossleiste (seit 2.0) – ohne die Grafikkarte, mit eigenem
 * Tiefenpuffer, nebenher in einem anderen Faden. Heraus kommt ein rundes Bildnis (64 × 64) mit dunkler Kontur, wie es
 * {@code tools/ruler_bars.py} für die vier großen Herrscher malt.
 */
final class LordPortrait {
    static final int SIZE = 64;
    /** Vierfach überabgetastet. */
    private static final int FINE = 4;
    private static final int W = SIZE * FINE;
    private static final int OUTLINE = 0xFF0A080C;
    // das Licht der Welt: von vorn oben links und von hinten oben rechts
    private static final Vector3f SUN = new Vector3f(0.2f, -1.0f, -0.7f).normalize();
    private static final Vector3f SKY = new Vector3f(-0.2f, -1.0f, 0.7f).normalize();

    private final float[] depth = new float[W * W];
    private final int[] color = new int[W * W];
    private final Matrix4f camera = new Matrix4f();
    private final Vector3f eye;
    private final float focus = W * 0.5f / (float) Math.tan(Math.toRadians(15.0));
    private final NativeImage skin;
    private final int skinW;
    private final int skinH;

    private LordPortrait(NativeImage skin, float distance, float height) {
        this.skin = skin;
        this.skinW = skin.getWidth();
        this.skinH = skin.getHeight();
        Vector3f target = new Vector3f(0.3f / 16.0f, height / 16.0f, 0.0f);
        // schräg von vorn: erst um die Hochachse, dann ein wenig von oben
        Matrix4f turn = new Matrix4f().rotateX(3.0f * Mth.DEG_TO_RAD).rotateY(-26.0f * Mth.DEG_TO_RAD);
        this.camera.translation(0.0f, 0.0f, distance).mul(turn).translate(-target.x, -target.y, -target.z);
        this.eye = this.camera.invert(new Matrix4f()).transformPosition(0.0f, 0.0f, 0.0f, new Vector3f());
    }

    /**
     * Das Bildnis (0xAARRGGBB je Bildpunkt).
     *
     * @param root   ein eigens gebackener Knochenbaum in Ruhe – niemand sonst fasst ihn an
     * @param hidden Knochen, die (samt allem daran) nicht zu sehen sind
     */
    static int[] draw(ModelPart root, NativeImage skin, Set<String> hidden, float distance, float height) {
        LordPortrait portrait = new LordPortrait(skin, distance, height);
        root.visit(new PoseStack(), (pose, path, index, cube) -> {
            for (String bone : path.split("/")) {
                if (hidden.contains(bone)) {
                    return;
                }
            }
            for (ModelPart.Polygon polygon : cube.polygons) {
                portrait.face(pose.pose(), polygon);
            }
        });
        return portrait.round();
    }

    private void face(org.joml.Matrix4fc pose, ModelPart.Polygon polygon) {
        ModelPart.Vertex[] corners = polygon.vertices();
        Vector3f[] at = new Vector3f[4];
        Vector3f middle = new Vector3f();
        for (int i = 0; i < 4; i++) {
            at[i] = pose.transformPosition(corners[i].worldX(), corners[i].worldY(), corners[i].worldZ(), new Vector3f());
            middle.add(at[i]);
        }
        Vector3f normal = pose.transformDirection(polygon.normal().x(), polygon.normal().y(), polygon.normal().z(), new Vector3f());
        if (normal.lengthSquared() < 1.0e-8f || normal.dot(middle.mul(0.25f).sub(this.eye)) >= 0.0f) {
            return;                                                                         // abgewandt
        }
        normal.normalize();
        float light = Math.min(1.0f, 0.4f + 0.6f * (Math.max(0.0f, normal.dot(SUN)) + Math.max(0.0f, normal.dot(SKY)))) * 1.14f;
        float[][] v = new float[4][];
        for (int i = 0; i < 4; i++) {
            Vector3f p = this.camera.transformPosition(at[i]);
            float w = 1.0f / Math.max(p.z, 0.03f);
            v[i] = new float[] {W * 0.5f + p.x * w * this.focus, W * 0.5f + p.y * w * this.focus, w, corners[i].u() * w, corners[i].v() * w};
        }
        this.triangle(v[0], v[1], v[2], light);
        this.triangle(v[0], v[2], v[3], light);
    }

    private void triangle(float[] a, float[] b, float[] c, float light) {
        float area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(area) < 1.0e-6f) {
            return;
        }
        int x0 = Math.max(0, Mth.floor(Math.min(a[0], Math.min(b[0], c[0]))));
        int x1 = Math.min(W - 1, Mth.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int y0 = Math.max(0, Mth.floor(Math.min(a[1], Math.min(b[1], c[1]))));
        int y1 = Math.min(W - 1, Mth.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        for (int y = y0; y <= y1; y++) {
            float py = y + 0.5f;
            for (int x = x0; x <= x1; x++) {
                float px = x + 0.5f;
                float wa = ((b[0] - px) * (c[1] - py) - (b[1] - py) * (c[0] - px)) / area;
                float wb = ((c[0] - px) * (a[1] - py) - (c[1] - py) * (a[0] - px)) / area;
                float wc = 1.0f - wa - wb;
                if (wa < 0.0f || wb < 0.0f || wc < 0.0f) {
                    continue;
                }
                float w = wa * a[2] + wb * b[2] + wc * c[2];
                int i = y * W + x;
                if (w <= this.depth[i]) {
                    continue;
                }
                float u = (wa * a[3] + wb * b[3] + wc * c[3]) / w;
                float t = (wa * a[4] + wb * b[4] + wc * c[4]) / w;
                int texel = this.skin.getPixel(Mth.clamp((int) (u * this.skinW), 0, this.skinW - 1), Mth.clamp((int) (t * this.skinH), 0, this.skinH - 1));
                if (texel >>> 24 < 26) {
                    continue;
                }
                this.depth[i] = w;
                this.color[i] = 0xFF000000 | Math.min(255, Math.round((texel >> 16 & 255) * light)) << 16
                        | Math.min(255, Math.round((texel >> 8 & 255) * light)) << 8 | Math.min(255, Math.round((texel & 255) * light));
            }
        }
    }

    /** Verkleinern, etwas kräftiger färben, rund ausschneiden, Kontur. */
    private int[] round() {
        int[] small = new int[SIZE * SIZE];
        boolean[] solid = new boolean[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int r = 0;
                int g = 0;
                int b = 0;
                int n = 0;
                for (int j = 0; j < FINE; j++) {
                    for (int i = 0; i < FINE; i++) {
                        int c = this.color[(y * FINE + j) * W + x * FINE + i];
                        if (c != 0) {
                            r += c >> 16 & 255;
                            g += c >> 8 & 255;
                            b += c & 255;
                            n++;
                        }
                    }
                }
                if (n * 2 < FINE * FINE || Math.hypot(x - 31.5, y - 31.5) > 29.5) {
                    continue;
                }
                float grey = (0.299f * r + 0.587f * g + 0.114f * b) / n;
                solid[y * SIZE + x] = true;
                small[y * SIZE + x] = 0xFF000000 | rich(r / (float) n, grey) << 16 | rich(g / (float) n, grey) << 8 | rich(b / (float) n, grey);
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (!solid[y * SIZE + x] && Math.hypot(x - 31.5, y - 31.5) <= 31.5 && beside(solid, x, y)) {
                    small[y * SIZE + x] = OUTLINE;
                }
            }
        }
        return small;
    }

    private static int rich(float value, float grey) {
        float strong = grey + (value - grey) * 1.12f;
        return Mth.clamp(Math.round(112.0f + (strong - 112.0f) * 1.08f), 0, 255);
    }

    private static boolean beside(boolean[] solid, int x, int y) {
        for (int j = -2; j <= 2; j++) {
            for (int i = -2; i <= 2; i++) {
                if (Math.abs(i) + Math.abs(j) <= 3 && x + i >= 0 && x + i < SIZE && y + j >= 0 && y + j < SIZE && solid[(y + j) * SIZE + x + i]) {
                    return true;
                }
            }
        }
        return false;
    }
}
