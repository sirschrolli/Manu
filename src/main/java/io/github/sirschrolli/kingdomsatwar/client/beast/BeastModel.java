package io.github.sirschrolli.kingdomsatwar.client.beast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Ein geformtes Wesen als Modell für Minecraft: Jeder Knochen ist ein gewöhnliches {@link ModelPart}, nur besteht sein Körper aus vielen kleinen Vierecken
 * ({@link BeastCube}). Es gibt je Feinheit eines für den Körper, eines nur mit dem, was leuchtet, und ein etwas dickeres für die Aura nach einem Blitzschlag.
 */
public final class BeastModel<S extends EntityRenderState> extends EntityModel<S> {
    public enum Layer {
        BODY, GLOW, AURA
    }

    /** So dick (Modelleinheiten) liegt die Aura auf. */
    private static final float AURA = 1.3f / 16.0f;

    private final BeastShape shape;
    private final Build build;
    private final Function<S, BeastPose> pose;
    private final Quaternionf turn = new Quaternionf();
    private final Vector3f angles = new Vector3f();

    private record Build(ModelPart root, ModelPart[] parts, BeastCube.View view, boolean loose) {}

    private BeastModel(BeastShape shape, Build build, Function<S, BeastPose> pose) {
        super(build.root());
        this.shape = shape;
        this.build = build;
        this.pose = pose;
    }

    public static <S extends EntityRenderState> BeastModel<S> create(BeastShape shape, int detail, Layer layer, boolean loose, Function<S, BeastPose> pose) {
        BeastShape.Detail data = shape.details[Math.min(detail, shape.details.length - 1)];
        float[][][] quads = layer == Layer.GLOW ? data.glow() : data.quads();
        BeastCube.View view = new BeastCube.View();
        List<Map<String, ModelPart>> children = new ArrayList<>();
        ModelPart[] parts = new ModelPart[shape.bones.length];
        Map<String, ModelPart> top = new LinkedHashMap<>();
        float[] rest = new float[shape.bones.length * 3];
        for (int i = 0; i < parts.length; i++) {
            BeastShape.Bone bone = shape.bones[i];
            int p = bone.parent() * 3;
            rest[i * 3] = bone.x() + (p < 0 ? 0.0f : rest[p]);
            rest[i * 3 + 1] = bone.y() + (p < 0 ? 0.0f : rest[p + 1]);
            rest[i * 3 + 2] = bone.z() + (p < 0 ? 0.0f : rest[p + 2]);
            float[][] sides = layer == Layer.AURA ? swell(quads[i], rest[i * 3] / 16.0f, rest[i * 3 + 1] / 16.0f, rest[i * 3 + 2] / 16.0f) : quads[i];
            boolean empty = true;
            for (float[] side : sides) {
                empty &= side.length == 0;
            }
            children.add(new LinkedHashMap<>());
            parts[i] = new ModelPart(empty ? List.of() : List.of(new BeastCube(sides, view)), children.get(i));
            (bone.parent() < 0 || loose ? top : children.get(bone.parent())).put(bone.name(), parts[i]);
        }
        return new BeastModel<>(shape, new Build(new ModelPart(List.of(), top), parts, view, loose), pose);
    }

    /**
     * Nur ein Körperteil (mit allem, was daran hängt) als stilles Modell, mittig und mit der Unterseite auf null, {@code size} Modelleinheiten breit – für
     * Köpfe als Block und Gegenstand. Knochen, deren Name mit {@code lid} beginnt, gehören zur Tarnung und bleiben fort.
     */
    public static ModelPart piece(BeastShape shape, int detail, String bone, float size) {
        float[][][] quads = shape.details[Math.min(detail, shape.details.length - 1)].quads();
        int from = shape.bone(bone);
        int count = shape.bones.length;
        boolean[] in = new boolean[count];
        float[][] at = new float[count][3];
        float[] low = {1.0e9f, 1.0e9f, 1.0e9f};
        float[] high = {-1.0e9f, -1.0e9f, -1.0e9f};
        BeastCube.View view = new BeastCube.View();
        ModelPart[] parts = new ModelPart[count];
        List<Map<String, ModelPart>> children = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BeastShape.Bone b = shape.bones[i];
            children.add(new LinkedHashMap<>());
            in[i] = i == from || b.parent() >= 0 && in[b.parent()] && !b.name().startsWith("lid");
            if (!in[i]) {
                continue;
            }
            parts[i] = new ModelPart(List.of(new BeastCube(quads[i], view)), children.get(i));
            if (i != from) {
                at[i] = new float[] {at[b.parent()][0] + b.x(), at[b.parent()][1] + b.y(), at[b.parent()][2] + b.z()};
                parts[i].x = b.x();
                parts[i].y = b.y();
                parts[i].z = b.z();
                children.get(b.parent()).put(b.name(), parts[i]);
            }
            for (int side = 0; side < 6; side++) {
                int axis = side >> 1;
                float[] q = quads[i][side];
                for (int k = 0; k < q.length; k += 9) {
                    grow(low, high, axis, at[i][axis] + q[k] * 16.0f, 0.0f);
                    int one = axis == 0 ? 1 : 0;
                    int two = axis == 2 ? 1 : 2;
                    grow(low, high, one, at[i][one] + q[k + 1] * 16.0f, q[k + 3] * 16.0f);
                    grow(low, high, two, at[i][two] + q[k + 2] * 16.0f, q[k + 4] * 16.0f);
                }
            }
        }
        ModelPart piece = parts[from];
        float scale = size / Math.max(1.0f, high[0] - low[0]);
        piece.xScale = piece.yScale = piece.zScale = scale;
        piece.x = -(low[0] + high[0]) * 0.5f * scale;
        piece.y = -high[1] * scale;
        piece.z = -(low[2] + high[2]) * 0.5f * scale;
        return new ModelPart(List.of(), Map.of("piece", piece));
    }

    private static void grow(float[] low, float[] high, int axis, float from, float length) {
        low[axis] = Math.min(low[axis], Math.min(from, from + length));
        high[axis] = Math.max(high[axis], Math.max(from, from + length));
    }

    /** Dieselben Vierecke, ringsum etwas nach außen gerückt; das Bild liegt nach dem Ort darauf, damit die Aura über den ganzen Körper zieht. */
    private static float[][] swell(float[][] sides, float x, float y, float z) {
        float[][] out = new float[6][];
        for (int s = 0; s < 6; s++) {
            float[] q = sides[s].clone();
            float way = (s & 1) == 0 ? -1.0f : 1.0f;
            int axis = s >> 1;
            float ra = axis == 0 ? y : x;
            float rb = axis == 2 ? y : z;
            for (int i = 0; i < q.length; i += 9) {
                q[i] += way * AURA;
                q[i + 1] -= AURA;
                q[i + 2] -= AURA;
                q[i + 3] += 2.0f * AURA;
                q[i + 4] += 2.0f * AURA;
                q[i + 5] = (rb + q[i + 2]) * 0.25f;
                q[i + 6] = (ra + q[i + 1]) * 0.5f;
                q[i + 7] = q[i + 5] + q[i + 4] * 0.25f;
                q[i + 8] = q[i + 6] + q[i + 3] * 0.5f;
            }
            out[s] = q;
        }
        return out;
    }

    @Override
    public void setupAnim(S state) {
        BeastPose now = this.pose.apply(state);
        this.build.view().cull = now.cull;
        float[] b = now.bones;
        for (int i = 0; i < this.build.parts().length; i++) {
            ModelPart part = this.build.parts()[i];
            int o = i * BeastShape.STEP;
            if (Math.abs(b[o + 7]) < 0.01f && Math.abs(b[o + 9]) < 0.01f || Math.abs(b[o + 8]) < 0.002f) {
                part.visible = false;
                continue;
            }
            part.visible = true;
            BeastShape.Bone bone = this.shape.bones[i];
            boolean loose = this.build.loose();
            part.x = b[o + 4] + (loose ? 0.0f : bone.x());
            part.y = b[o + 5] + (loose ? 0.0f : bone.y());
            part.z = b[o + 6] + (loose ? 0.0f : bone.z());
            this.turn.set(b[o], b[o + 1], b[o + 2], b[o + 3]).getEulerAnglesZYX(this.angles);
            part.xRot = this.angles.x;
            part.yRot = this.angles.y;
            part.zRot = this.angles.z;
            part.xScale = b[o + 7];
            part.yScale = b[o + 8];
            part.zScale = b[o + 9];
        }
    }
}
