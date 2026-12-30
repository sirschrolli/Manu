package io.github.sirschrolli.kingdomsatwar.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Der Körper eines Knochens: statt eines Quaders tausend kleine Vierecke, nach ihren sechs Seiten geordnet. Weil alle Vierecke einer Seite dieselbe Richtung
 * haben, kostet jedes nur ein paar Additionen; und was dem Betrachter den Rücken zeigt, wird gar nicht erst gezeichnet.
 */
final class BeastCube extends ModelPart.Cube {
    /** Was für alle Knochen eines Modells gilt, während es gezeichnet wird. */
    static final class View {
        /** Darf weggelassen werden, was dem Auge abgewandt ist (nur im Spiel; in Menüs steht das Auge woanders)? */
        boolean cull;
    }

    private final float[][] sides;
    private final View view;
    private final Vector3f normal = new Vector3f();

    BeastCube(float[][] sides, View view) {
        super(0, 0, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f, 0.0f, 0.0f, 0.0f, false, 64.0f, 64.0f, Set.of());
        this.sides = sides;
        this.view = view;
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
        Matrix4f m = pose.pose();
        float tx = m.m30();
        float ty = m.m31();
        float tz = m.m32();
        for (int side = 0; side < 6; side++) {
            float[] q = this.sides[side];
            if (q.length == 0) {
                continue;
            }
            float way = (side & 1) == 0 ? -1.0f : 1.0f;
            int axis = side >> 1;
            Vector3f n = pose.transformNormal(axis == 0 ? way : 0.0f, axis == 1 ? way : 0.0f, axis == 2 ? way : 0.0f, this.normal);
            float nx = n.x();
            float ny = n.y();
            float nz = n.z();
            // die Achse der Ebene und die beiden, in denen die Vierecke liegen
            float ex = axis == 0 ? m.m00() : axis == 1 ? m.m10() : m.m20();
            float ey = axis == 0 ? m.m01() : axis == 1 ? m.m11() : m.m21();
            float ez = axis == 0 ? m.m02() : axis == 1 ? m.m12() : m.m22();
            float ax = axis == 0 ? m.m10() : m.m00();
            float ay = axis == 0 ? m.m11() : m.m01();
            float az = axis == 0 ? m.m12() : m.m02();
            float bx = axis == 2 ? m.m10() : m.m20();
            float by = axis == 2 ? m.m11() : m.m21();
            float bz = axis == 2 ? m.m12() : m.m22();
            // Rechte-Hand-Regel: a × b zeigt bei der ersten und dritten Achse entlang der Achse, bei der zweiten dagegen
            boolean forward = way > 0.0f == (axis != 1);
            float far = nx * tx + ny * ty + nz * tz;
            float step = nx * ex + ny * ey + nz * ez;
            for (int i = 0; i < q.length; i += 9) {
                float e = q[i];
                if (this.view.cull && far + step * e >= 0.0f) {
                    continue;
                }
                float a = q[i + 1];
                float b = q[i + 2];
                float px = tx + ex * e + ax * a + bx * b;
                float py = ty + ey * e + ay * a + by * b;
                float pz = tz + ez * e + az * a + bz * b;
                float la = q[i + 3];
                float lb = q[i + 4];
                float dax = ax * la;
                float day = ay * la;
                float daz = az * la;
                float dbx = bx * lb;
                float dby = by * lb;
                float dbz = bz * lb;
                float u0 = q[i + 5];
                float v0 = q[i + 6];
                float u1 = q[i + 7];
                float v1 = q[i + 8];
                out.addVertex(px, py, pz, color, u0, v0, overlay, light, nx, ny, nz);
                if (forward) {
                    out.addVertex(px + dax, py + day, pz + daz, color, u0, v1, overlay, light, nx, ny, nz);
                } else {
                    out.addVertex(px + dbx, py + dby, pz + dbz, color, u1, v0, overlay, light, nx, ny, nz);
                }
                out.addVertex(px + dax + dbx, py + day + dby, pz + daz + dbz, color, u1, v1, overlay, light, nx, ny, nz);
                if (forward) {
                    out.addVertex(px + dbx, py + dby, pz + dbz, color, u1, v0, overlay, light, nx, ny, nz);
                } else {
                    out.addVertex(px + dax, py + day, pz + daz, color, u0, v1, overlay, light, nx, ny, nz);
                }
            }
        }
    }
}
