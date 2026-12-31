package io.github.sirschrolli.kingdomsatwar.client.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Schulterplatten, Armschienen, Kniekacheln, Stiefelsporen (seit 2.0): Teile, die eine Rüstung an Arme und Beine setzt. Hat das Modell Gelenke, hängt jedes an
 * dem Stück, an dem es sitzt – die Armschiene am Unterarm, die Kniekachel am Unterschenkel.
 */
public final class LimbParts {
    /** Ein Stück und wo es hängt (0: Oberarm oder Schenkel, 1: Unterarm oder Unterschenkel, 2: Fuß). */
    private record Piece(int joint, ModelPart part) {}

    private static final Map<ModelPart, List<Piece>> KNOWN = new WeakHashMap<>();

    private LimbParts() {}

    /** Zeichnet {@code part} an das Glied {@code limb}, wie immer – oder an dessen Gelenke verteilt. */
    public static void at(ModelPart limb, ModelPart part, PoseStack stack, Consumer<ModelPart> submit) {
        boolean arm = limb.hasChild("forearm");
        boolean leg = limb.hasChild("shin");
        if (!arm && !leg) {
            stack.pushPose();
            limb.translateAndRotate(stack);
            submit.accept(part);
            stack.popPose();
            return;
        }
        ModelPart lower = limb.getChild(arm ? "forearm" : "shin");
        for (Piece piece : KNOWN.computeIfAbsent(part, p -> split(p, lower, arm ? null : lower.getChild("foot")))) {
            stack.pushPose();
            limb.translateAndRotate(stack);
            if (piece.joint > 0) {
                lower.translateAndRotate(stack);
            }
            if (piece.joint > 1) {
                lower.getChild("foot").translateAndRotate(stack);
            }
            submit.accept(piece.part);
            stack.popPose();
        }
    }

    private static List<Piece> split(ModelPart part, ModelPart lower, ModelPart foot) {
        PartPose knee = lower.getInitialPose();
        float first = knee.y();
        float second = foot == null ? Float.MAX_VALUE : first + foot.getInitialPose().y();
        List<List<ModelPart.Cube>> cubes = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        List<Map<String, ModelPart>> children = List.of(new HashMap<>(), new HashMap<>(), new HashMap<>());
        PartPose own = part.getInitialPose();
        for (ModelPart.Cube cube : ZombieJoints.cubes(part)) {
            Vector3f middle = middle(List.of(cube), Map.of());
            cubes.get(joint(own.y() + middle.y, first, second)).add(cube);
        }
        ZombieJoints.children(part).forEach((name, child) -> {
            PartPose pose = child.getInitialPose();
            Vector3f middle = middle(ZombieJoints.cubes(child), ZombieJoints.children(child));
            matrix(pose).transformPosition(middle);
            children.get(joint(own.y() + middle.y, first, second)).put(name, child);
        });
        List<Piece> pieces = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            if (cubes.get(i).isEmpty() && children.get(i).isEmpty()) {
                continue;
            }
            float x = i == 0 ? 0.0f : knee.x();
            float y = i == 0 ? 0.0f : i == 1 ? first : second;
            PartPose pose = PartPose.offsetAndRotation(own.x() - x, own.y() - y, own.z(), own.xRot(), own.yRot(), own.zRot());
            pieces.add(new Piece(i, ZombieJoints.part(cubes.get(i), children.get(i), pose)));
        }
        return pieces;
    }

    private static int joint(float y, float first, float second) {
        return y < first ? 0 : y < second ? 1 : 2;
    }

    private static Matrix4f matrix(PartPose pose) {
        return new Matrix4f().translation(pose.x(), pose.y(), pose.z()).rotateZYX(pose.zRot(), pose.yRot(), pose.xRot()).scale(pose.xScale(), pose.yScale(), pose.zScale());
    }

    /** Die Mitte von allem, was dieses Teil zeigt (in seinem eigenen Raum). */
    private static Vector3f middle(List<ModelPart.Cube> cubes, Map<String, ModelPart> children) {
        Vector3f lo = new Vector3f(Float.MAX_VALUE);
        Vector3f hi = new Vector3f(-Float.MAX_VALUE);
        grow(cubes, children, new Matrix4f(), lo, hi);
        return lo.x > hi.x ? new Vector3f() : lo.add(hi).mul(0.5f);
    }

    private static void grow(List<ModelPart.Cube> cubes, Map<String, ModelPart> children, Matrix4f at, Vector3f lo, Vector3f hi) {
        for (ModelPart.Cube cube : cubes) {
            for (ModelPart.Polygon polygon : cube.polygons) {
                for (ModelPart.Vertex vertex : polygon.vertices()) {
                    Vector3f p = at.transformPosition(new Vector3f(vertex.x(), vertex.y(), vertex.z()));
                    lo.min(p);
                    hi.max(p);
                }
            }
        }
        children.values().forEach(child -> grow(ZombieJoints.cubes(child), ZombieJoints.children(child), new Matrix4f(at).mul(matrix(child.getInitialPose())), lo, hi));
    }
}
