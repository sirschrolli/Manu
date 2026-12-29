package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.GraveHands;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.SeveredLimb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Hände aus dem Boden (seit 2.0): Fünf Arme brechen ringsum aus der Erde, beugen sich zueinander, greifen zu und zerren. */
public class GraveHandsRenderer extends EntityRenderer<GraveHands, GraveHandsRenderer.State> {
    private static final int ARMS = 5;

    public static final class State extends EntityRenderState {
        Shambler.LimbLook look = new Shambler.LimbLook(Shambler.Kind.REVENANT, 0);
        float yaw;
        float height;
        float grip;
        float shake;
        float age;
        int seed;
    }

    private final LimbParts limbs;

    public GraveHandsRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.limbs = new LimbParts(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GraveHands entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.look = entity.look();
        state.yaw = entity.getYRot();
        state.height = entity.height(partialTicks);
        state.grip = entity.grip(partialTicks);
        state.shake = entity.shake(partialTicks);
        state.age = entity.tickCount + partialTicks;
        state.seed = entity.getId() * 31;
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.height > 0.01f) {
            RenderType type = RenderTypes.entityCutout(LimbParts.texture(state.look));
            for (int i = 0; i < ARMS; i++) {
                ModelPart arm = this.limbs.limb(state.look.kind(), (i & 1) == 0 ? SeveredLimb.Part.RIGHT_ARM : SeveredLimb.Part.LEFT_ARM);
                int h = state.seed + i * 7919;
                float around = state.yaw + i * (360.0f / ARMS) + (h % 23 - 11);
                float out = 0.62f + (h % 7) * 0.02f;
                float phase = i * 1.7f;
                // jeder kommt einen Augenblick nach dem anderen
                float up = Mth.clamp(state.height * 1.35f - i * 0.07f, 0.0f, 1.0f);
                stack.pushPose();
                stack.rotate(Axis.YP.rotationDegrees(around));
                stack.translate(0.0f, 0.0f, out);
                float sway = Mth.sin(state.age * 0.85f + phase) * (5.0f + 9.0f * state.shake) + Mth.sin(state.age * 0.31f + phase * 2.0f) * 4.0f;
                float lean = Mth.lerp(state.grip, -14.0f, 30.0f) + Mth.sin(state.age * 0.6f + phase) * 4.0f;
                stack.rotate(Axis.XP.rotationDegrees(-lean));
                stack.rotate(Axis.ZP.rotationDegrees(sway));
                // die Hand oben: Der Arm steht verkehrt herum in der Erde
                stack.translate(0.0f, -0.42f + 0.72f * up, 0.0f);
                stack.rotate(Axis.YP.rotationDegrees(h % 60 - 30.0f));
                collector.submitModelPart(arm, stack, type, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
                stack.popPose();
            }
        }
        super.submit(state, stack, collector, camera);
    }
}
