package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Zeichnet die Vierecke eines geformten Dings ({@link CreatorShape}), jedes an seinem Knochen ({@link CreatorStance}). Was dem Betrachter den Rücken zeigt, entfällt. */
final class CreatorMesh {
    private final Matrix3f linear = new Matrix3f();
    private final Matrix3f facing = new Matrix3f();

    /** {@code shining}: nur, was in dieser Gestalt leuchtet. */
    void draw(CreatorStance now, boolean shining, PoseStack.Pose at, VertexConsumer out, int light, int overlay, int color) {
        Matrix4f m = at.pose();
        int bit = 1 << now.form - 1;
        float[] q = now.shape.quads;
        for (int b = 0; b < now.shape.bones.length; b++) {
            CreatorShape.Bone bone = now.shape.bones[b];
            if (!now.shown[b] || bone.count() == 0) {
                continue;
            }
            // Knochen → Kamera (die Vierecke stehen in Modelleinheiten, das Bild rechnet in Blöcken)
            float px = now.place[b].x / 16.0f;
            float py = now.place[b].y / 16.0f;
            float pz = now.place[b].z / 16.0f;
            float tx = m.m00() * px + m.m10() * py + m.m20() * pz + m.m30();
            float ty = m.m01() * px + m.m11() * py + m.m21() * pz + m.m31();
            float tz = m.m02() * px + m.m12() * py + m.m22() * pz + m.m32();
            this.linear.set(m).mul(now.shape(b)).scale(1.0f / 16.0f);
            this.facing.set(at.normal()).mul(now.turn(b));
            float xx = this.linear.m00;
            float xy = this.linear.m01;
            float xz = this.linear.m02;
            float yx = this.linear.m10;
            float yy = this.linear.m11;
            float yz = this.linear.m12;
            float zx = this.linear.m20;
            float zy = this.linear.m21;
            float zz = this.linear.m22;
            float fxx = this.facing.m00;
            float fxy = this.facing.m01;
            float fxz = this.facing.m02;
            float fyx = this.facing.m10;
            float fyy = this.facing.m11;
            float fyz = this.facing.m12;
            float fzx = this.facing.m20;
            float fzy = this.facing.m21;
            float fzz = this.facing.m22;
            int end = bone.first() + now.shape.larger(bone, now.smallest);
            for (int i = bone.first(); i < end; i++) {
                if (shining && (now.shape.glow[i] & bit) == 0) {
                    continue;
                }
                int o = i * CreatorShape.STEP;
                float x = q[o];
                float y = q[o + 1];
                float z = q[o + 2];
                float ax = xx * x + yx * y + zx * z + tx;
                float ay = xy * x + yy * y + zy * z + ty;
                float az = xz * x + yz * y + zz * z + tz;
                x = q[o + 9];
                y = q[o + 10];
                z = q[o + 11];
                float nx = fxx * x + fyx * y + fzx * z;
                float ny = fxy * x + fyy * y + fzy * z;
                float nz = fxz * x + fyz * y + fzz * z;
                if (now.cull && nx * ax + ny * ay + nz * az >= 0.0f) {
                    continue;
                }
                x = q[o + 3];
                y = q[o + 4];
                z = q[o + 5];
                float ux = xx * x + yx * y + zx * z;
                float uy = xy * x + yy * y + zy * z;
                float uz = xz * x + yz * y + zz * z;
                x = q[o + 6];
                y = q[o + 7];
                z = q[o + 8];
                float vx = xx * x + yx * y + zx * z;
                float vy = xy * x + yy * y + zy * z;
                float vz = xz * x + yz * y + zz * z;
                float u0 = q[o + 12];
                float v0 = q[o + 13];
                float u1 = q[o + 14];
                float v1 = q[o + 15];
                out.addVertex(ax, ay, az, color, u0, v0, overlay, light, nx, ny, nz);
                out.addVertex(ax + vx, ay + vy, az + vz, color, u0, v1, overlay, light, nx, ny, nz);
                out.addVertex(ax + ux + vx, ay + uy + vy, az + uz + vz, color, u1, v1, overlay, light, nx, ny, nz);
                out.addVertex(ax + ux, ay + uy, az + uz, color, u1, v0, overlay, light, nx, ny, nz);
            }
        }
    }
}
