package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Die gläsernen Falter aus Iridias Gefolge (tools/wesen/iridia_bilder.py): je zwei Flügel, die um den Leib auf- und zuschlagen. */
final class Flock {
    static final RenderType SHAPE = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/iridia/falter.png"));
    private static final float CELL = 1.0f / GlassFlitterEntity.TINTS;
    /** Die Flügel nehmen nur den linken Teil ihres Feldes ein. */
    private static final float WIDE = 20.0f / 32.0f;

    private Flock() {}

    /** Immer dieselbe Zahl (0 bis 1) für dieselbe Nummer. */
    static float dice(int a, int b) {
        long h = a * 0x9E3779B97F4A7C15L ^ (b + 0x5851F42DL) * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h >>> 40) / (float) (1 << 24);
    }

    /**
     * Ein Falter.
     *
     * @param yaw   wohin er fliegt (Bogenmaß; 0: nach +z, im Uhrzeigersinn von oben)
     * @param pitch wie steil hinauf (Bogenmaß)
     * @param wings wie weit die Flügel oben sind (Bogenmaß: 0 flach, 1.5 senkrecht)
     * @param size  Länge eines Flügels (Blöcke)
     */
    static void butterfly(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float yaw, float pitch, float wings, float size, int tint, int light, int color) {
        float cy = Mth.cos(yaw);
        float sy = Mth.sin(yaw);
        float cp = Mth.cos(pitch);
        float sp = Mth.sin(pitch);
        // vorn, oben, links
        float fx = -sy * cp;
        float fy = sp;
        float fz = cy * cp;
        float ux = sy * sp;
        float uy = cp;
        float uz = -cy * sp;
        float cw = Mth.cos(wings);
        float sw = Mth.sin(wings);
        float long_ = size * 1.55f;
        float u0 = tint * CELL;
        float u1 = u0 + CELL * WIDE;
        for (int s = -1; s <= 1; s += 2) {
            float wx = s * cy * cw + ux * sw;
            float wy = uy * sw;
            float wz = s * sy * cw + uz * sw;
            float nx = fy * wz - fz * wy;
            float ny = fz * wx - fx * wz;
            float nz = fx * wy - fy * wx;
            if (ny < 0.0f) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            corner(pose, buffer, x + fx * long_ * 0.38f, y + fy * long_ * 0.38f, z + fz * long_ * 0.38f, u0, 0.0f, nx, ny, nz, light, color);
            corner(pose, buffer, x + fx * long_ * 0.38f + wx * size, y + fy * long_ * 0.38f + wy * size, z + fz * long_ * 0.38f + wz * size, u1, 0.0f, nx, ny, nz, light, color);
            corner(pose, buffer, x - fx * long_ * 0.62f + wx * size, y - fy * long_ * 0.62f + wy * size, z - fz * long_ * 0.62f + wz * size, u1, 1.0f, nx, ny, nz, light, color);
            corner(pose, buffer, x - fx * long_ * 0.62f, y - fy * long_ * 0.62f, z - fz * long_ * 0.62f, u0, 1.0f, nx, ny, nz, light, color);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
