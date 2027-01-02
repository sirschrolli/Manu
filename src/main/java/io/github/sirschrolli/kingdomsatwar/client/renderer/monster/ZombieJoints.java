package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.moves.SoftCube;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody;
import io.github.sirschrolli.kingdomsatwar.mixin.client.ModelPartAccess;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Gelenke für Menschengestalten (seit 2.0). Minecraft kennt nur ganze Arme und Beine; die Zombies knicken an Hüfte, Ellbogen, Knie und Knöchel.
 * {@link #split} teilt ein fertiges Modell beim Laden an diesen Stellen – die Bilder bleiben, wie sie sind, und es geht mit jedem: mit der Tracht der
 * Dorfbewohner, mit Rüstungen und mit Kindern. {@link #apply} legt dann eine Haltung ({@link ZombiePose}) darauf.
 *
 * <p>Die Teile, die Minecraft kennt (Leib, Kopf, Arme, Beine), bleiben an ihrem Platz und unter ihrem Namen; die unteren Stücke hängen als
 * Kinder daran („pelvis“, „forearm“, „shin“, „foot“). Was am Leib unterhalb der Taille hängt (Rock, Schürze, Geldbeutel), folgt der Hüfte.
 */
public final class ZombieJoints {
    /**
     * Wo die Gelenke sitzen, in den Maßen des Modells.
     *
     * @param waist die Taille am Leib
     * @param elbow der Ellbogen am Arm
     * @param armX  so weit neben ihrem Drehpunkt liegt die Mitte der Arme
     * @param size  Größe gegen die eines Erwachsenen (für kurze Glieder)
     */
    public record Build(float waist, float elbow, float armX, float knee, float ankle, float size) {
        public static final Build GROWN = new Build(9.0f, 4.0f, 1.0f, 5.0f, 10.0f, 1.0f);
        /** Spieler mit schmalen Armen. */
        public static final Build SLIM = new Build(9.0f, 4.0f, 0.5f, 5.0f, 10.0f, 1.0f);
        /** Kinder der Borstlinge haben ihre eigene, gedrungene Gestalt. */
        public static final Build BRISTLING_CHILD = new Build(0.75f, 2.5f, 0.0f, 1.667f, 3.333f, 0.34f);
    }

    /** Vom Ellbogen bis zur Mitte der Faust. */
    public static final float FORE = 5.0f;
    /** So weit greifen die Stücke ineinander, und so viel dünner ist das untere (sonst flimmert es). */
    private static final float OVERLAP = 1.0f;
    private static final float THIN = 0.06f;
    /** Das zweite Stück einer geteilten Schicht heißt wie das erste, mit diesem Zeichen. */
    private static final String TWIN = "~";
    /** Die Kutte und die Schürzen drehen sich um diese Höhe des Leibs. */
    private static final float ROBE_PIVOT = 11.0f;

    private final Build build;
    private final ModelPart head;
    private final @Nullable ModelPart jaw;
    private final ModelPart body;
    private final ModelPart pelvis;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightForearm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final Map<String, ModelPart> hung = new LinkedHashMap<>();
    private final List<ModelPart[]> twins = new ArrayList<>();
    /** So viele Einheiten des Modells sind eine Einheit des Gerüsts. */
    private final float unit;
    private final Quaternionf relative = new Quaternionf();
    private final Quaternionf own = new Quaternionf();
    private final Vector3f at = new Vector3f();
    private final Vector3f offset = new Vector3f();
    private final Vector3f angles = new Vector3f();

    /** Die Gelenke eines Modells, das {@link #split} geteilt hat. */
    public ZombieJoints(ModelPart root, Build build) {
        this.build = build;
        this.head = root.getChild("head");
        this.jaw = this.head.hasChild("jaw") ? this.head.getChild("jaw") : null;
        this.body = root.getChild("body");
        this.pelvis = this.body.getChild("pelvis");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightForearm = this.rightArm.getChild("forearm");
        this.leftForearm = this.leftArm.getChild("forearm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        this.unit = (24.0f - this.rightLeg.getInitialPose().y()) / 12.0f;
        children(this.body).forEach((name, part) -> {
            if (part != this.pelvis && below(part, build)) {
                this.hung.put(name, part);
            }
        });
        this.pair(this.body, this.pelvis);
        for (ModelPart arm : new ModelPart[] {this.rightArm, this.leftArm}) {
            this.pair(arm, arm.getChild("forearm"));
        }
        for (ModelPart leg : new ModelPart[] {this.rightLeg, this.leftLeg}) {
            this.pair(leg, leg.getChild("shin"));
            this.pair(leg, leg.getChild("shin").getChild("foot"));
        }
    }

    private void pair(ModelPart upper, ModelPart lower) {
        children(lower).forEach((name, part) -> {
            if (name.endsWith(TWIN)) {
                this.twins.add(new ModelPart[] {upper.getChild(name.substring(0, name.length() - TWIN.length())), part});
            }
        });
    }

    // =====================================================================================
    // Teilen
    // =====================================================================================

    public static List<ModelPart.Cube> cubes(ModelPart part) {
        return ((ModelPartAccess) (Object) part).kingdomsatwar$cubes();
    }

    public static Map<String, ModelPart> children(ModelPart part) {
        return ((ModelPartAccess) (Object) part).kingdomsatwar$children();
    }

    public static ModelPart part(List<ModelPart.Cube> cubes, Map<String, ModelPart> children, PartPose pose) {
        ModelPart part = new ModelPart(List.copyOf(cubes), Map.copyOf(children));
        part.setInitialPose(pose);
        part.loadPose(pose);
        return part;
    }

    /** Dasselbe Modell mit Gelenken. */
    public static ModelPart split(ModelPart root, Build build) {
        Map<String, ModelPart> parts = new HashMap<>(children(root));
        parts.putAll(limbs(root, build, false));
        return part(cubes(root), parts, root.getInitialPose());
    }

    /** So weit vor und hinter dem Gelenk reicht der Bogen eines weichen Glieds: Taille, Ellbogen, Knie, Knöchel. */
    private static final float[] SOFT_WAIST = {2.6f};
    private static final float[] SOFT_ELBOW = {2.7f};
    private static final float[] SOFT_KNEE = {2.7f, 1.4f};

    private static Map<String, ModelPart> limbs(ModelPart root, Build build, boolean soft) {
        Map<String, ModelPart> limbs = new HashMap<>();
        limbs.put("body", cut(root.getChild("body"), 0.0f, build, soft ? SOFT_WAIST : null, new float[] {build.waist}, "pelvis"));
        limbs.put("right_arm", cut(root.getChild("right_arm"), -build.armX, build, soft ? SOFT_ELBOW : null, new float[] {build.elbow}, "forearm"));
        limbs.put("left_arm", cut(root.getChild("left_arm"), build.armX, build, soft ? SOFT_ELBOW : null, new float[] {build.elbow}, "forearm"));
        limbs.put("right_leg", cut(root.getChild("right_leg"), 0.0f, build, soft ? SOFT_KNEE : null, new float[] {build.knee, build.ankle}, "shin", "foot"));
        limbs.put("left_leg", cut(root.getChild("left_leg"), 0.0f, build, soft ? SOFT_KNEE : null, new float[] {build.knee, build.ankle}, "shin", "foot"));
        return limbs;
    }

    /**
     * Teilt ein Modell an Ort und Stelle: Alles, was Minecraft (oder eine andere Mod) schon kennt – Arme, Beine, Ärmel, Jacke –, bleibt dasselbe Teil und
     * verliert nur sein unteres Stück an ein neues Kind. Die Glieder biegen sich weich ({@link SoftCube}).
     */
    public static void splitInPlace(ModelPart root, Build build) {
        limbs(root, build, true).forEach((name, cut) -> {
            ModelPart limb = root.getChild(name);
            Map<String, ModelPart> now = new HashMap<>(children(cut));
            children(limb).forEach((child, old) -> {
                ModelPart piece = now.get(child);
                if (piece != null && piece != old) {
                    replace(old, cubes(piece), children(piece));
                    now.put(child, old);
                }
            });
            replace(limb, cubes(cut), now);
        });
    }

    private static void replace(ModelPart part, List<ModelPart.Cube> cubes, Map<String, ModelPart> children) {
        ModelPartAccess access = (ModelPartAccess) (Object) part;
        access.kingdomsatwar$setCubes(List.copyOf(cubes));
        access.kingdomsatwar$setChildren(Map.copyOf(children));
    }

    /** Hat dieses Modell schon Gelenke? */
    public static boolean jointed(ModelPart root) {
        return root.hasChild("body") && root.getChild("body").hasChild("pelvis");
    }

    /**
     * Teilt ein Glied an diesen Höhen. Jedes Stück hängt am vorigen, sein Drehpunkt ist das Gelenk.
     *
     * @param middle so weit neben dem Drehpunkt des Glieds liegt seine Mitte
     * @param soft   so weit reicht an jedem Gelenk der Bogen (null: Das Glied zerfällt dort in zwei Stücke)
     */
    private static ModelPart cut(ModelPart limb, float middle, Build build, float @Nullable [] soft, float[] joints, String... names) {
        int count = joints.length + 1;
        List<List<ModelPart.Cube>> cubes = new ArrayList<>();
        List<Map<String, ModelPart>> layers = new ArrayList<>();
        // was sich weich biegt, bleibt ganz (und wird erst gebaut, wenn die Gelenke stehen); alles andere wird verteilt
        List<ModelPart.Cube> whole = soft == null ? List.of() : cubes(limb).stream().filter(cube -> seams(span(cube), build, joints).length > 2).toList();
        List<ModelPart.Cube> rest = whole.isEmpty() ? cubes(limb) : cubes(limb).stream().filter(cube -> !whole.contains(cube)).toList();
        Map<String, List<ModelPart.Cube>> wholeLayers = new HashMap<>();
        for (int i = 0; i < count; i++) {
            cubes.add(pieces(rest, middle, build, joints, i));
            layers.add(new HashMap<>());
        }
        children(limb).forEach((name, layer) -> {
            // eine Schicht darüber (Jacke, Ärmel, Hose) wird mit geteilt; alles andere bleibt am ersten Stück
            boolean flat = layer.getInitialPose().equals(PartPose.ZERO) && children(layer).isEmpty() && !below(layer, build);
            if (!flat || !cuts(cubes(layer), build, joints)) {
                layers.getFirst().put(name, layer);
                return;
            }
            if (soft != null) {
                wholeLayers.put(name, cubes(layer));
                return;
            }
            for (int i = 0; i < count; i++) {
                layers.get(i).put(i == 0 ? name : name + TWIN, part(pieces(cubes(layer), middle, build, joints, i), Map.of(), PartPose.ZERO));
            }
        });
        SoftCube.Joint[] bends = new SoftCube.Joint[count - 1];
        for (int i = count - 1; i > 0; i--) {
            PartPose pose = i == 1 ? PartPose.offset(middle, joints[0], 0.0f) : PartPose.offset(0.0f, joints[i - 1] - joints[i - 2], 0.0f);
            ModelPart lower = part(cubes.get(i), layers.get(i), pose);
            layers.get(i - 1).put(names[i - 1], lower);
            if (soft != null) {
                bends[i - 1] = new SoftCube.Joint(lower, middle, joints[i - 1], soft[i - 1] * build.size);
            }
        }
        List<ModelPart.Cube> first = new ArrayList<>(cubes.getFirst());
        whole.forEach(cube -> first.add(new SoftCube(cube, bends)));
        wholeLayers.forEach((name, layer) -> layers.getFirst().put(name, part(layer.stream().map(cube -> (ModelPart.Cube) new SoftCube(cube, bends)).toList(), Map.of(), PartPose.ZERO)));
        return part(first, layers.getFirst(), limb.getInitialPose());
    }

    /** Hängt dieses Teil am Leib unterhalb der Taille? */
    private static boolean below(ModelPart part, Build build) {
        float lo = Float.MAX_VALUE;
        float hi = -Float.MAX_VALUE;
        for (ModelPart.Cube cube : cubes(part)) {
            float[] span = span(cube);
            lo = Math.min(lo, span[0]);
            hi = Math.max(hi, span[1]);
        }
        return lo <= hi && part.getInitialPose().y() + (lo + hi) * 0.5f > build.waist && part.getInitialPose().y() + lo > build.waist - 2.0f * build.size;
    }

    private static boolean cuts(List<ModelPart.Cube> cubes, Build build, float[] joints) {
        for (ModelPart.Cube cube : cubes) {
            if (seams(span(cube), build, joints).length > 2) {
                return true;
            }
        }
        return false;
    }

    /**
     * Wo ein Quader zerteilt wird: sein Anfang, die Gelenke darin, sein Ende. Kleine Stücke (Armreif, Schulterplatte) werden nicht zersägt, und was
     * nur ein wenig über ein Gelenk ragt, bleibt beim Nachbarn.
     */
    private static float[] seams(float[] span, Build build, float[] joints) {
        float[] out = new float[joints.length + 2];
        int n = 0;
        out[n++] = span[0];
        if (span[1] - span[0] > 4.8f * build.size) {
            for (float joint : joints) {
                if (span[0] < joint - 0.8f * build.size && span[1] > joint + 0.8f * build.size) {
                    out[n++] = joint;
                }
            }
        }
        out[n++] = span[1];
        return Arrays.copyOf(out, n);
    }

    /** Was von diesen Quadern zum Stück {@code index} gehört, gerechnet von dessen Gelenk aus. */
    private static List<ModelPart.Cube> pieces(List<ModelPart.Cube> cubes, float middle, Build build, float[] joints, int index) {
        float from = index == 0 ? -1.0e3f : joints[index - 1];
        float to = index == joints.length ? 1.0e3f : joints[index];
        float dx = index == 0 ? 0.0f : middle;
        float dy = index == 0 ? 0.0f : joints[index - 1];
        List<ModelPart.Cube> out = new ArrayList<>();
        for (ModelPart.Cube cube : cubes) {
            float[] seams = seams(span(cube), build, joints);
            for (int i = 0; i + 1 < seams.length; i++) {
                float center = (seams[i] + seams[i + 1]) * 0.5f;
                if (center >= from && center < to) {
                    out.add(slice(cube, i == 0 ? seams[0] : seams[i] - OVERLAP * build.size, seams[i + 1], dx, dy, i == 0 ? 0.0f : THIN));
                }
            }
        }
        return out;
    }

    private static float[] span(ModelPart.Cube cube) {
        float lo = Float.MAX_VALUE;
        float hi = -Float.MAX_VALUE;
        for (ModelPart.Polygon polygon : cube.polygons) {
            for (ModelPart.Vertex vertex : polygon.vertices()) {
                lo = Math.min(lo, vertex.y());
                hi = Math.max(hi, vertex.y());
            }
        }
        return new float[] {lo, hi};
    }

    /**
     * Ein Stück eines Quaders von der Höhe {@code lo} bis {@code hi}, verschoben um (−dx, −dy). Seine Seiten zeigen genau den Teil des Bildes, den sie
     * auch vorher zeigten; die Schnittflächen bekommen das, was vorn neben dem Schnitt zu sehen ist.
     */
    static ModelPart.Cube slice(ModelPart.Cube cube, float lo, float hi, float dx, float dy, float thin) {
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        ModelPart.Polygon front = null;
        for (ModelPart.Polygon polygon : cube.polygons) {
            for (ModelPart.Vertex v : polygon.vertices()) {
                minX = Math.min(minX, v.x());
                maxX = Math.max(maxX, v.x());
                minZ = Math.min(minZ, v.z());
                maxZ = Math.max(maxZ, v.z());
            }
            if (polygon.normal().z() < -0.5f) {
                front = polygon;
            }
        }
        float[] span = span(cube);
        float cx = (minX + maxX) * 0.5f;
        float cz = (minZ + maxZ) * 0.5f;
        List<ModelPart.Polygon> out = new ArrayList<>();
        for (ModelPart.Polygon polygon : cube.polygons) {
            ModelPart.Vertex[] old = polygon.vertices();
            ModelPart.Vertex[] now = new ModelPart.Vertex[old.length];
            boolean cap = Math.abs(polygon.normal().y()) > 0.5f;
            for (int i = 0; i < old.length; i++) {
                ModelPart.Vertex v = old[i];
                float y = Mth.clamp(v.y(), lo, hi);
                float u = v.u();
                float w = v.v();
                if (cap) {
                    if (Math.abs(y - v.y()) > 1.0e-3f && front != null) {
                        // Schnittfläche: das Bild der Vorderseite, vom Schnitt aus ins Stück hinein
                        float inside = v.z() - minZ;
                        float row = y == lo ? Math.min(hi, lo + inside) : Math.max(lo, hi - inside);
                        u = texture(front, v.x(), row, true);
                        w = texture(front, v.x(), row, false);
                    }
                } else if (Math.abs(y - v.y()) > 1.0e-4f) {
                    for (ModelPart.Vertex other : old) {
                        if (Math.abs(other.x() - v.x()) < 1.0e-3f && Math.abs(other.z() - v.z()) < 1.0e-3f && Math.abs(other.y() - v.y()) > 1.0e-3f) {
                            float k = (y - v.y()) / (other.y() - v.y());
                            u = Mth.lerp(k, v.u(), other.u());
                            w = Mth.lerp(k, v.v(), other.v());
                            break;
                        }
                    }
                }
                float x = v.x() - Math.signum(v.x() - cx) * thin;
                float z = v.z() - Math.signum(v.z() - cz) * thin;
                now[i] = new ModelPart.Vertex(x - dx, y - dy, z, u, w);
            }
            out.add(new ModelPart.Polygon(now, polygon.normal()));
        }
        // (ein Quader mit ebenso vielen Flächen; seine Ecken werden gleich ersetzt)
        EnumSet<Direction> faces = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) {
            if (faces.size() < out.size()) {
                faces.add(direction);
            }
        }
        float top = Math.max(lo, span[0]) - dy;
        ModelPart.Cube piece = new ModelPart.Cube(0, 0, minX - dx, top, minZ, maxX - minX, Math.min(hi, span[1]) - dy - top, maxZ - minZ, 0.0f, 0.0f, 0.0f, false, 64.0f, 64.0f, faces);
        for (int i = 0; i < piece.polygons.length; i++) {
            piece.polygons[i] = out.get(i);
        }
        return piece;
    }

    /** Welche Stelle des Bildes eine Seitenfläche an diesem Ort zeigt. */
    private static float texture(ModelPart.Polygon side, float x, float y, boolean horizontal) {
        ModelPart.Vertex a = side.vertices()[0];
        ModelPart.Vertex across = null;
        ModelPart.Vertex down = null;
        for (ModelPart.Vertex v : side.vertices()) {
            if (Math.abs(v.y() - a.y()) < 1.0e-3f && Math.abs(v.x() - a.x()) > 1.0e-3f) {
                across = v;
            } else if (Math.abs(v.x() - a.x()) < 1.0e-3f && Math.abs(v.y() - a.y()) > 1.0e-3f) {
                down = v;
            }
        }
        if (across == null || down == null) {
            return horizontal ? a.u() : a.v();
        }
        float kx = (x - a.x()) / (across.x() - a.x());
        float ky = (y - a.y()) / (down.y() - a.y());
        return horizontal ? a.u() + kx * (across.u() - a.u()) + ky * (down.u() - a.u()) : a.v() + kx * (across.v() - a.v()) + ky * (down.v() - a.v());
    }

    // =====================================================================================
    // Bewegen
    // =====================================================================================

    /** Legt die Haltung auf das Modell (nachdem Minecraft seine eigene ausgerechnet hat) und lässt weg, was ihm fehlt. */
    public void apply(ZombiePose pose) {
        this.bend(pose);
        boolean legs = (pose.lost & ZombieBody.LEGS) == 0;
        this.rightArm.visible = (pose.lost & ZombieBody.RIGHT_ARM) == 0;
        this.leftArm.visible = (pose.lost & ZombieBody.LEFT_ARM) == 0;
        this.rightLeg.getChild("shin").visible = legs;
        this.leftLeg.getChild("shin").visible = legs;
        this.head.visible = (pose.lost & ZombieBody.HEAD) == 0;
        this.twins();
    }

    /** Die unteren Stücke einer Schicht sind zu sehen, wenn es das obere ist (Ärmel, Jacke, Hose). */
    public void twins() {
        for (ModelPart[] twin : this.twins) {
            twin[1].visible = twin[0].visible;
        }
    }

    /** Alle Gelenke gerade: Das Modell sieht aus wie vor dem Teilen. */
    public void straighten() {
        this.pelvis.resetPose();
        for (ModelPart arm : new ModelPart[] {this.rightForearm, this.leftForearm}) {
            arm.resetPose();
        }
        for (ModelPart leg : new ModelPart[] {this.rightLeg, this.leftLeg}) {
            leg.getChild("shin").resetPose();
            leg.getChild("shin").getChild("foot").resetPose();
        }
        this.twins();
    }

    /** Legt die Haltung auf das Modell. */
    public void bend(ZombiePose pose) {
        Quaternionf chest = pose.turn[ZombiePose.CHEST];
        Quaternionf hips = pose.turn[ZombiePose.HIPS];
        float waist = this.build.waist;
        // der Leib dreht sich um die Taille
        PartPose rest = this.body.getInitialPose();
        float scale = rest.yScale();
        Vector3f w = pose.place[ZombiePose.CHEST];
        this.at.set(rest.x() + this.unit * w.x, rest.y() + scale * waist + this.unit * (w.y - ZombiePose.WAIST), rest.z() + this.unit * w.z);
        chest.transform(this.offset.set(0.0f, scale * waist, 0.0f));
        this.put(this.body, chest, this.at.sub(this.offset));
        this.relative.set(chest).conjugate().mul(hips);
        this.pelvis.x = 0.0f;
        this.pelvis.y = waist;
        this.pelvis.z = 0.0f;
        this.rotate(this.pelvis, this.relative);
        this.hang(pose);
        // Kopf
        rest = this.head.getInitialPose();
        w = pose.place[ZombiePose.HEAD];
        this.put(this.head, pose.turn[ZombiePose.HEAD], this.at.set(rest.x() + this.unit * w.x, rest.y() + this.unit * w.y, rest.z() + this.unit * w.z));
        if (this.jaw != null) {
            this.rotate(this.jaw, pose.local(ZombiePose.JAW, this.own));
        }
        // Arme und Beine
        this.arm(this.rightArm, this.rightForearm, -1.0f, pose.ownRight, pose, ZombiePose.ARM_R);
        this.arm(this.leftArm, this.leftForearm, 1.0f, pose.ownLeft, pose, ZombiePose.ARM_L);
        this.leg(this.rightLeg, -1.0f, pose, ZombiePose.THIGH_R);
        this.leg(this.leftLeg, 1.0f, pose, ZombiePose.THIGH_L);
    }

    /** Rock, Schürze, Beutel: Sie hängen an der Hüfte, und der Stoff geht mit den Beinen. */
    private void hang(ZombiePose pose) {
        if (this.hung.isEmpty()) {
            return;
        }
        float right = pitch(pose.local(ZombiePose.THIGH_R, this.own));
        float left = pitch(pose.local(ZombiePose.THIGH_L, this.own));
        for (Map.Entry<String, ModelPart> entry : this.hung.entrySet()) {
            ModelPart part = entry.getValue();
            this.at.set(part.x, part.y, part.z);
            switch (entry.getKey()) {
                case "robe" -> {
                    pose.local(ZombiePose.ROBE, this.own);
                    this.at.y -= ROBE_PIVOT;
                    this.own.transform(this.at);
                    this.at.y += ROBE_PIVOT;
                }
                case "flap_front" -> this.own.rotationX(Math.min(0.0f, Math.min(right, left)) * 0.95f);
                case "flap_back" -> this.own.rotationX(Math.max(0.0f, Math.max(right, left)) * 0.95f);
                default -> this.own.rotationZYX(part.zRot, part.yRot, part.xRot);
            }
            this.at.y -= this.build.waist;
            this.relative.transform(this.at);
            this.at.y += this.build.waist;
            this.own.premul(this.relative);
            this.put(part, this.own, this.at);
        }
    }

    private static float pitch(Quaternionf turn) {
        Vector3f down = turn.transform(new Vector3f(0.0f, 1.0f, 0.0f));
        return (float) Math.atan2(down.z, Math.max(0.05f, down.y));
    }

    private void arm(ModelPart arm, ModelPart forearm, float side, float own, ZombiePose pose, int bone) {
        PartPose rest = arm.getInitialPose();
        float scale = rest.xScale();
        float middle = side * this.build.armX;
        Vector3f p = pose.place[bone];
        if (own >= 1.0f) {
            // er hält einen Speer (einen Schild …), wie Minecraft es zeigt: nur die Schulter geht mit
            this.own.rotationZYX(arm.zRot, arm.yRot, arm.xRot);
        } else if (own > 0.0f) {
            this.own.set(pose.turn[bone]).slerp(this.relative.rotationZYX(arm.zRot, arm.yRot, arm.xRot), own);
        } else {
            this.own.set(pose.turn[bone]);
        }
        this.at.set(rest.x() + scale * middle + this.unit * (p.x - side * ZombiePose.SHOULDER_X), rest.y() + this.unit * (p.y - ZombiePose.SHOULDER_Y), rest.z() + this.unit * p.z);
        this.own.transform(this.offset.set(scale * middle, 0.0f, 0.0f));
        this.put(arm, this.own, this.at.sub(this.offset));
        forearm.x = middle;
        forearm.y = this.build.elbow;
        forearm.z = 0.0f;
        if (own >= 1.0f) {
            forearm.setRotation(0.0f, 0.0f, 0.0f);
        } else {
            pose.local(bone + 1, this.own);
            if (own > 0.0f) {
                this.own.slerp(this.relative.identity(), own);
            }
            this.rotate(forearm, this.own);
        }
    }

    private void leg(ModelPart leg, float side, ZombiePose pose, int bone) {
        PartPose rest = leg.getInitialPose();
        Vector3f p = pose.place[bone];
        this.at.set(rest.x() + this.unit * (p.x - side * ZombiePose.HIP_X), rest.y() + this.unit * (p.y - 12.0f), rest.z() + this.unit * p.z);
        this.put(leg, pose.turn[bone], this.at);
        ModelPart shin = leg.getChild("shin");
        this.rotate(shin, pose.local(bone + 1, this.own));
        this.rotate(shin.getChild("foot"), pose.local(bone + 2, this.own));
    }

    private void put(ModelPart part, Quaternionf turn, Vector3f place) {
        part.x = place.x;
        part.y = place.y;
        part.z = place.z;
        this.rotate(part, turn);
    }

    /** Minecraft dreht erst um x, dann um y, dann um z. */
    private void rotate(ModelPart part, Quaternionf turn) {
        turn.getEulerAnglesZYX(this.angles);
        part.xRot = this.angles.x;
        part.yRot = this.angles.y;
        part.zRot = this.angles.z;
    }

    /** Für das, was er in der Hand hält: Lage des Unterarms, gerechnet von der Schulter aus wie bei einem ganzen Arm. */
    public void toHand(HumanoidArm side, PoseStack stack) {
        boolean right = side == HumanoidArm.RIGHT;
        ModelPart arm = right ? this.rightArm : this.leftArm;
        ModelPart forearm = right ? this.rightForearm : this.leftForearm;
        arm.translateAndRotate(stack);
        forearm.translateAndRotate(stack);
        stack.translate(-forearm.x / 16.0f, -forearm.y / 16.0f, 0.0f);
    }

    /** Die Mitte der Faust: Lage des Unterarms, der Ursprung in der Handfläche. */
    public void toPalm(HumanoidArm side, PoseStack stack) {
        boolean right = side == HumanoidArm.RIGHT;
        (right ? this.rightArm : this.leftArm).translateAndRotate(stack);
        (right ? this.rightForearm : this.leftForearm).translateAndRotate(stack);
        stack.translate(0.0f, FORE / 16.0f, 0.0f);
    }

    /** Von der Schulter bis zur Mitte der Faust ist es im Modell so weit (Ellbogen und Unterarm). */
    public float reach() {
        return this.build.elbow + FORE;
    }

    /** So weit liegt die Mitte des Arms neben seinem Drehpunkt. */
    public float armX() {
        return this.build.armX;
    }
}
