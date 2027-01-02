package io.github.sirschrolli.kingdomsatwar.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;

/**
 * Die Flughaut eines Drachen in einem Bild: Ihre Punkte hängen an den Fingern, am Arm und an der Flanke; der Wind wölbt sie dazwischen auf. So spannt sie sich
 * beim Schlag, erschlafft im Aufschwung und faltet sich, wenn er die Flügel anlegt.
 */
public final class DragonSkin {
    /** Je Haut: je Punkt Ort (Blöcke) und Senkrechte. */
    private final float[][] points;
    private final BeastShape shape;

    public DragonSkin(DragonPoser poser) {
        this(poser.shape, poser.frames, poser.places, poser.wind);
    }

    /** Dasselbe für jedes andere Wesen mit Häuten ({@code frames}, {@code places}: wo seine Knochen gerade liegen). */
    public DragonSkin(BeastShape shape, Matrix3f[] frames, float[] places, float wind) {
        this.shape = shape;
        this.points = new float[shape.skins.length][];
        for (int s = 0; s < this.points.length; s++) {
            this.points[s] = stretch(shape.skins[s], frames, places, wind);
        }
    }

    private static float[] stretch(BeastShape.Skin skin, Matrix3f[] frames, float[] places, float wind) {
        int n = skin.u().length;
        float[] out = new float[n * 6];
        for (int i = 0; i < n; i++) {
            float x = 0.0f;
            float y = 0.0f;
            float z = 0.0f;
            int[] bones = skin.bones()[i];
            float[] pull = skin.pulls()[i];
            for (int k = 0; k < bones.length; k++) {
                Matrix3f m = frames[bones[k]];
                int o = bones[k] * 3;
                float a = pull[k * 4];
                float b = pull[k * 4 + 1];
                float c = pull[k * 4 + 2];
                float w = pull[k * 4 + 3];
                x += m.m00() * a + m.m10() * b + m.m20() * c + w * places[o];
                y += m.m01() * a + m.m11() * b + m.m21() * c + w * places[o + 1];
                z += m.m02() * a + m.m12() * b + m.m22() * c + w * places[o + 2];
            }
            out[i * 6] = x;
            out[i * 6 + 1] = y;
            out[i * 6 + 2] = z;
        }
        level(skin.quads(), out);
        if (Math.abs(wind) > 0.05f) {
            for (int i = 0; i < n; i++) {
                float w = skin.billow()[i] * wind;
                out[i * 6] += out[i * 6 + 3] * w;
                out[i * 6 + 1] += out[i * 6 + 4] * w;
                out[i * 6 + 2] += out[i * 6 + 5] * w;
            }
            level(skin.quads(), out);
        }
        for (int i = 0; i < n; i++) {
            out[i * 6] /= 16.0f;
            out[i * 6 + 1] /= 16.0f;
            out[i * 6 + 2] /= 16.0f;
        }
        return out;
    }

    /** Die Senkrechten aller Punkte: das Mittel aus den Vierecken ringsum. */
    private static void level(int[] quads, float[] p) {
        for (int i = 0; i < p.length; i += 6) {
            p[i + 3] = p[i + 4] = p[i + 5] = 0.0f;
        }
        for (int q = 0; q < quads.length; q += 4) {
            int a = quads[q] * 6;
            int b = quads[q + 1] * 6;
            int c = quads[q + 2] * 6;
            int d = quads[q + 3] * 6;
            float ux = p[c] - p[a];
            float uy = p[c + 1] - p[a + 1];
            float uz = p[c + 2] - p[a + 2];
            float vx = p[d] - p[b];
            float vy = p[d + 1] - p[b + 1];
            float vz = p[d + 2] - p[b + 2];
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            for (int k = 0; k < 4; k++) {
                int o = quads[q + k] * 6;
                p[o + 3] += nx;
                p[o + 4] += ny;
                p[o + 5] += nz;
            }
        }
        for (int i = 0; i < p.length; i += 6) {
            float n = Mth.sqrt(p[i + 3] * p[i + 3] + p[i + 4] * p[i + 4] + p[i + 5] * p[i + 5]);
            float f = n > 1.0e-6f ? 1.0f / n : 0.0f;
            p[i + 3] *= f;
            p[i + 4] = n > 1.0e-6f ? p[i + 4] * f : 1.0f;
            p[i + 5] *= f;
        }
    }

    /**
     * Was durch sie auf den Boden fällt (Iridias Flügel sind aus Glas): jeder Punkt entlang der Strahlen {@code (sx, sz)} auf die Ebene {@code floor} gelegt. Alles im Raum des
     * Modells, das auf dem Kopf steht: Unten ist +y.
     */
    public void cast(PoseStack.Pose pose, VertexConsumer buffer, float floor, float sx, float sz, int light, int color) {
        for (int s = 0; s < this.points.length; s++) {
            BeastShape.Skin skin = this.shape.skins[s];
            float[] p = this.points[s];
            for (int i : skin.quads()) {
                int o = i * 6;
                float h = Math.max(0.0f, floor - p[o + 1]);
                buffer.addVertex(pose, p[o] + h * sx, floor, p[o + 2] + h * sz).setColor(color).setUv(skin.u()[i], skin.v()[i])
                        .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, -1.0f, 0.0f);
            }
        }
    }

    public void draw(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        for (int s = 0; s < this.points.length; s++) {
            BeastShape.Skin skin = this.shape.skins[s];
            float[] p = this.points[s];
            for (int i : skin.quads()) {
                int o = i * 6;
                buffer.addVertex(pose, p[o], p[o + 1], p[o + 2]).setColor(color).setUv(skin.u()[i], skin.v()[i]).setOverlay(overlay).setLight(light)
                        .setNormal(pose, p[o + 3], p[o + 4], p[o + 5]);
            }
        }
    }
}
