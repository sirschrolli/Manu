package io.github.sirschrolli.kingdomsatwar.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Der Schwanz eines Drachen geht nicht durch den Boden: Jedes Glied, das tiefer reichte, hebt sich gerade so weit, dass es
 * aufliegt, und das nächste holt den Unterschied wieder ein, soweit der Boden es lässt. Neigt sich der Rumpf nach hinten
 * (Sitzen, Stampfen, Sternenregen, Ring), steckte der Schwanz sonst bis zu vier Blöcke tief in der Erde.
 */
public final class TailGround {
    /** So tief darf der Schwanz reichen (Modell-Einheiten: 24 liegt unter den Füßen). */
    private static final float GROUND = 23.8f;
    /** Mehr hebt sich ein Glied nie (Bogenmaß). */
    private static final float MAX_LIFT = 1.5f;

    private final ModelPart body;
    private final ModelPart[] tail;
    private final float[][] ends;
    private final Matrix4f at = new Matrix4f();

    public TailGround(ModelPart body, ModelPart[] tail, float[][] ends) {
        this.body = body;
        this.tail = tail;
        this.ends = ends;
    }

    /**
     * Je Glied die Ecken seiner hinteren Hälfte (x, y, z hintereinander) samt allem, was fest daran sitzt. Wo ein Glied
     * anfängt, bestimmt das vorige.
     */
    public static float[][] ends(ModelPart[] tail) {
        float[][] ends = new float[tail.length][];
        for (int i = 0; i < tail.length; i++) {
            String next = "/tail" + (i + 2);
            Matrix4f home = place(new Matrix4f(), tail[i]).invert();
            List<Vector3f> corners = new ArrayList<>();
            tail[i].visit(new PoseStack(), (pose, path, index, cube) -> {
                if (path.contains(next)) {
                    return;
                }
                for (ModelPart.Polygon polygon : cube.polygons) {
                    for (ModelPart.Vertex v : polygon.vertices()) {
                        Vector3f corner = pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), new Vector3f()).mul(16.0f);
                        corner = home.transformPosition(corner);
                        if (!corners.contains(corner)) {
                            corners.add(corner);
                        }
                    }
                }
            });
            float far = 0.0f;
            for (Vector3f corner : corners) {
                far = Math.max(far, corner.z);
            }
            float half = far * 0.5f;
            corners.removeIf(corner -> corner.z < half);
            ends[i] = new float[corners.size() * 3];
            for (int k = 0; k < corners.size(); k++) {
                ends[i][3 * k] = corners.get(k).x;
                ends[i][3 * k + 1] = corners.get(k).y;
                ends[i][3 * k + 2] = corners.get(k).z;
            }
        }
        return ends;
    }

    /** Nach der Haltung anzuwenden; in der Luft ({@code air} = 1) hängt der Schwanz frei. */
    public void apply(float air) {
        if (air > 0.5f) {
            return;
        }
        float ground = GROUND + 200.0f * air;
        place(this.at.identity(), this.body);
        ModelPart root = this.tail[0];
        float height = ground - this.at.transformPosition(root.x, root.y, root.z, new Vector3f()).y;
        // Steckt schon der Rumpf in der Erde (er steigt gerade heraus), kommt der Schwanz mit ihm
        float free = Mth.clamp(1.0f + height / 6.0f, 0.0f, 1.0f);
        if (free <= 0.0f) {
            return;
        }
        float lift = 0.0f;
        for (int i = 0; i < this.tail.length; i++) {
            ModelPart link = this.tail[i];
            link.xRot -= lift;
            lift = this.lift(link, this.ends[i], ground) * free;
            link.xRot += lift;
            place(this.at, link);
        }
    }

    /** Um wie viel sich dieses Glied heben muss, damit keine seiner Ecken unter den Boden reicht. */
    private float lift(ModelPart link, float[] ends, float ground) {
        Matrix4f m = new Matrix4f(this.at).translate(link.x, link.y, link.z).rotateZ(link.zRot).rotateY(link.yRot);
        float lift = 0.0f;
        for (int k = 0; k < ends.length; k += 3) {
            // Höhe einer Ecke, wenn sich das Glied um x neigt: base + r · cos(x − phase)
            float base = m.m31() + m.m01() * ends[k];
            float p = m.m11() * ends[k + 1] + m.m21() * ends[k + 2];
            float q = m.m21() * ends[k + 1] - m.m11() * ends[k + 2];
            float r = Mth.sqrt(p * p + q * q);
            if (base + r <= ground) {
                continue;
            }
            float free = (float) Math.acos(Mth.clamp((ground - base) / r, -1.0f, 1.0f));
            float now = link.xRot - (float) Math.atan2(q, p);
            now -= Mth.TWO_PI * Mth.floor((now + Mth.PI) / Mth.TWO_PI);
            if (now > -free && now < free) {
                lift = Math.max(lift, free - now);
            }
        }
        return Math.min(lift, MAX_LIFT);
    }

    /** Hängt an {@code m} die Lage eines Teils an, wie {@link ModelPart#translateAndRotate}. */
    private static Matrix4f place(Matrix4f m, ModelPart part) {
        return m.translate(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot).scale(part.xScale, part.yScale, part.zScale);
    }
}
