package io.github.sirschrolli.kingdomsatwar.client.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Ein Arm, ein Bein, ein Leib, der sich weich biegt (seit 2.0): Statt an Ellbogen, Knie und Taille in zwei Kisten zu zerfallen, läuft der Quader dort in einem
 * runden Bogen weiter. Wie weit, sagen die Gelenke, die am Glied hängen („forearm“, „shin“ …): Vor dem Bogen liegt alles wie das Glied selbst, dahinter genau
 * wie das Gelenk – was der Spieler in der Hand hält, passt darum immer. Das Bild der Haut bleibt, wie es ist, und biegt sich mit.
 */
public final class SoftCube extends ModelPart.Cube {
    /**
     * Ein Gelenk im Glied.
     *
     * @param part  das Teil, das dahinter hängt (seine Drehung biegt)
     * @param x     die Mitte des Glieds
     * @param y     so weit unten im Glied sitzt es
     * @param reach so weit davor und dahinter reicht der Bogen
     */
    public record Joint(ModelPart part, float x, float y, float reach) {}

    /** In so viele Stücke ist ein Bogen geteilt. */
    private static final int PIECES = 7;

    private final Joint[] joints;
    /** Die Höhen der Ringe, von oben nach unten. */
    private final float[] rings;
    /** Je Seitenfläche zwei Kanten: x, z, u oben, v oben, u unten, v unten; dann die Normale (x, z) und ob die Ecken unten beginnen. */
    private final float[][] sides;
    private final ModelPart.@Nullable Polygon[] caps;

    private final Quaternionf[] turn;
    private final Vector3f[] shift;
    private final Quaternionf[] bend;
    private final float[] angle;
    private final float[] twist;
    private final Vector3f[] axis;
    private final Vector3f[] toward;
    /** Je Ring: Mitte und Lage. */
    private final Vector3f[] middle;
    private final Quaternionf[] way;

    public SoftCube(ModelPart.Cube cube, Joint... joints) {
        super(0, 0, cube.minX, cube.minY, cube.minZ, cube.maxX - cube.minX, cube.maxY - cube.minY, cube.maxZ - cube.minZ, 0.0f, 0.0f, 0.0f, false, 64.0f, 64.0f,
                faces(cube.polygons.length));
        System.arraycopy(cube.polygons, 0, this.polygons, 0, this.polygons.length);
        this.joints = joints;
        float lo = Float.MAX_VALUE;
        float hi = -Float.MAX_VALUE;
        for (ModelPart.Polygon polygon : cube.polygons) {
            for (ModelPart.Vertex vertex : polygon.vertices()) {
                lo = Math.min(lo, vertex.y());
                hi = Math.max(hi, vertex.y());
            }
        }
        this.rings = rings(lo, hi, joints);
        List<float[]> sides = new ArrayList<>();
        this.caps = new ModelPart.Polygon[2];
        for (ModelPart.Polygon polygon : cube.polygons) {
            if (Math.abs(polygon.normal().y()) > 0.5f) {
                this.caps[polygon.vertices()[0].y() < (lo + hi) * 0.5f ? 0 : 1] = polygon;
            } else {
                sides.add(side(polygon, lo, hi));
            }
        }
        this.sides = sides.toArray(float[][]::new);
        int count = joints.length;
        this.turn = quaternions(count + 1);
        this.shift = vectors(count + 1);
        this.bend = quaternions(count);
        this.angle = new float[count];
        this.twist = new float[count];
        this.axis = vectors(count);
        this.toward = vectors(count);
        this.middle = vectors(this.rings.length);
        this.way = quaternions(this.rings.length);
    }

    private static EnumSet<Direction> faces(int count) {
        EnumSet<Direction> faces = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) {
            if (faces.size() < count) {
                faces.add(direction);
            }
        }
        return faces;
    }

    private static Quaternionf[] quaternions(int count) {
        Quaternionf[] out = new Quaternionf[count];
        for (int i = 0; i < count; i++) {
            out[i] = new Quaternionf();
        }
        return out;
    }

    private static Vector3f[] vectors(int count) {
        Vector3f[] out = new Vector3f[count];
        for (int i = 0; i < count; i++) {
            out[i] = new Vector3f();
        }
        return out;
    }

    private static float[] rings(float lo, float hi, Joint[] joints) {
        List<Float> out = new ArrayList<>();
        out.add(lo);
        for (Joint joint : joints) {
            for (int i = 0; i <= PIECES; i++) {
                float y = joint.y - joint.reach + 2.0f * joint.reach * i / PIECES;
                if (y > out.getLast() + 0.01f && y < hi - 0.01f) {
                    out.add(y);
                }
            }
        }
        out.add(hi);
        float[] rings = new float[out.size()];
        for (int i = 0; i < rings.length; i++) {
            rings[i] = out.get(i);
        }
        return rings;
    }

    private static float[] side(ModelPart.Polygon polygon, float lo, float hi) {
        ModelPart.Vertex[] v = polygon.vertices();
        int s = Math.abs(v[0].y() - v[1].y()) < 1.0e-3f ? 0 : 1;
        ModelPart.Vertex a = v[s];
        ModelPart.Vertex b = v[(s + 1) % 4];
        ModelPart.Vertex c = v[(s + 2) % 4];
        ModelPart.Vertex d = v[(s + 3) % 4];
        boolean below = a.y() > c.y();
        // a–d und b–c sind die senkrechten Kanten
        ModelPart.Vertex at = below ? d : a;
        ModelPart.Vertex ab = below ? a : d;
        ModelPart.Vertex bt = below ? c : b;
        ModelPart.Vertex bb = below ? b : c;
        return new float[] {a.x(), a.z(), at.u(), at.v(), ab.u(), ab.v(), b.x(), b.z(), bt.u(), bt.v(), bb.u(), bb.v(), polygon.normal().x(), polygon.normal().z(), below ? 1.0f : 0.0f};
    }

    // =====================================================================================
    // Biegen
    // =====================================================================================

    private final Quaternionf work = new Quaternionf();
    private final Vector3f point = new Vector3f();
    private final Vector3f normal = new Vector3f();

    /** Wohin jeder Ring gerade gehört. */
    private void bend() {
        this.turn[0].identity();
        this.shift[0].set(0.0f);
        for (int k = 0; k < this.joints.length; k++) {
            Joint joint = this.joints[k];
            Quaternionf r = this.bend[k].rotationZYX(joint.part.zRot, joint.part.yRot, joint.part.xRot);
            r.transform(this.point.set(0.0f, 1.0f, 0.0f));
            float sin = Mth.sqrt(this.point.x * this.point.x + this.point.z * this.point.z);
            this.angle[k] = (float) Math.atan2(sin, this.point.y);
            if (sin > 1.0e-4f) {
                this.toward[k].set(this.point.x / sin, 0.0f, this.point.z / sin);
            } else {
                this.toward[k].set(0.0f, 0.0f, -1.0f);
            }
            // die Achse, um die sich „nach unten“ dorthin dreht
            this.axis[k].set(0.0f, 1.0f, 0.0f).cross(this.toward[k]);
            this.work.rotationAxis(this.angle[k], this.axis[k].x, this.axis[k].y, this.axis[k].z).conjugate().mul(r);
            this.twist[k] = Mth.wrapDegrees(2.0f * (float) Math.atan2(this.work.y, this.work.w) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            r.transform(this.point.set(joint.x, joint.y, 0.0f)).negate().add(joint.x, joint.y, 0.0f);
            this.turn[k].transform(this.point);
            this.shift[k + 1].set(this.shift[k]).add(this.point);
            this.turn[k + 1].set(this.turn[k]).mul(r);
        }
        for (int i = 0; i < this.rings.length; i++) {
            this.ring(i);
        }
    }

    private void ring(int i) {
        float y = this.rings[i];
        int piece = 0;
        for (int k = 0; k < this.joints.length; k++) {
            Joint joint = this.joints[k];
            if (y >= joint.y + joint.reach - 1.0e-3f) {
                piece = k + 1;
                continue;
            }
            float t = (y - joint.y + joint.reach) / (2.0f * joint.reach);
            if (t <= 0.0f) {
                break;
            }
            // im Bogen: ein Kreisstück, das vorn und hinten genau an die geraden Stücke anschließt
            float whole = this.angle[k];
            float part = whole * t;
            Vector3f c = this.middle[i].set(joint.x, joint.y - joint.reach, 0.0f);
            if (whole < 0.02f) {
                c.y += 2.0f * joint.reach * t;
            } else {
                float radius = joint.reach / (float) Math.tan(whole * 0.5f);
                float along = radius * Mth.sin(part);
                float off = radius * (1.0f - Mth.cos(part));
                c.add(this.toward[k].x * off, along, this.toward[k].z * off);
            }
            this.turn[k].transform(c).add(this.shift[k]);
            this.way[i].set(this.turn[k]).mul(this.work.rotationAxis(part, this.axis[k].x, this.axis[k].y, this.axis[k].z)).mul(this.work.rotationY(this.twist[k] * t));
            return;
        }
        float x = this.joints.length > 0 ? this.joints[0].x : 0.0f;
        this.turn[piece].transform(this.middle[i].set(x, y, 0.0f)).add(this.shift[piece]);
        this.way[i].set(this.turn[piece]);
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        this.bend();
        Matrix4f matrix = pose.pose();
        int last = this.rings.length - 1;
        float lo = this.rings[0];
        float span = this.rings[last] - lo;
        for (float[] side : this.sides) {
            boolean below = side[14] > 0.5f;
            for (int i = 0; i < last; i++) {
                int first = below ? i + 1 : i;
                int second = below ? i : i + 1;
                this.corner(pose, matrix, buffer, side, 0, first, (this.rings[first] - lo) / span, light, overlay, color);
                this.corner(pose, matrix, buffer, side, 6, first, (this.rings[first] - lo) / span, light, overlay, color);
                this.corner(pose, matrix, buffer, side, 6, second, (this.rings[second] - lo) / span, light, overlay, color);
                this.corner(pose, matrix, buffer, side, 0, second, (this.rings[second] - lo) / span, light, overlay, color);
            }
        }
        for (int end = 0; end < 2; end++) {
            ModelPart.Polygon cap = this.caps[end];
            if (cap == null) {
                continue;
            }
            int ring = end == 0 ? 0 : last;
            for (ModelPart.Vertex v : cap.vertices()) {
                this.way[ring].transform(this.normal.set(cap.normal()));
                this.put(pose, matrix, buffer, ring, v.x(), v.z(), v.u(), v.v(), light, overlay, color);
            }
        }
    }

    private void corner(PoseStack.Pose pose, Matrix4f matrix, VertexConsumer buffer, float[] side, int edge, int ring, float down, int light, int overlay, int color) {
        this.way[ring].transform(this.normal.set(side[12], 0.0f, side[13]));
        this.put(pose, matrix, buffer, ring, side[edge], side[edge + 1], Mth.lerp(down, side[edge + 2], side[edge + 4]), Mth.lerp(down, side[edge + 3], side[edge + 5]),
                light, overlay, color);
    }

    private void put(PoseStack.Pose pose, Matrix4f matrix, VertexConsumer buffer, int ring, float x, float z, float u, float v, int light, int overlay, int color) {
        float mid = this.joints.length > 0 ? this.joints[0].x : 0.0f;
        this.way[ring].transform(this.point.set(x - mid, 0.0f, z)).add(this.middle[ring]).div(16.0f);
        matrix.transformPosition(this.point);
        pose.transformNormal(this.normal, this.normal);
        buffer.addVertex(this.point.x, this.point.y, this.point.z, color, u, v, overlay, light, this.normal.x, this.normal.y, this.normal.z);
    }
}
