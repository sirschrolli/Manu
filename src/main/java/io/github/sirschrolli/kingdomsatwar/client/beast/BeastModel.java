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
