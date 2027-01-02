package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Schrolli der Schöpfer als Modell für Minecraft: ein einziges Teil, dessen „Quader“ aus allen Vierecken seines Leibs besteht ({@link CreatorShape}), jedes an
 * seinem Knochen ({@link CreatorPose}); gezeichnet werden sie von {@link CreatorMesh}.
 */
public final class CreatorModel extends EntityModel<SchrolliRenderState> {
    private final Body body;

    private CreatorModel(Body body) {
        super(new ModelPart(List.of(body), Map.of()));
        this.body = body;
    }

    /** {@code shining}: nur, was von selbst leuchtet. */
    public static CreatorModel create(boolean shining) {
        return new CreatorModel(new Body(shining));
    }

    @Override
    public void setupAnim(SchrolliRenderState state) {
        super.setupAnim(state);
        this.body.pose = state.figure;
    }

    private static final class Body extends ModelPart.Cube {
        private final CreatorMesh mesh = new CreatorMesh();
        private final boolean shining;
        private CreatorStance pose;

        Body(boolean shining) {
            super(0, 0, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f, 0.0f, 0.0f, 0.0f, false, 64.0f, 64.0f, Set.of());
            this.shining = shining;
        }

        @Override
        public void compile(PoseStack.Pose at, VertexConsumer out, int light, int overlay, int color) {
            if (this.pose != null) {
                this.mesh.draw(this.pose, this.shining, at, out, light, overlay, color);
            }
        }
    }
}
