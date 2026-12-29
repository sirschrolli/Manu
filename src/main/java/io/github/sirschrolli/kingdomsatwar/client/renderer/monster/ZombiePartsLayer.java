package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.SeveredLimb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Wo einem Zombie etwas fehlt, sieht man Fleisch und Knochen; und reißt er sich den Arm aus, hält er ihn einen Augenblick in der Hand (seit 2.0). */
public class ZombiePartsLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    private final ModelPart rightShoulder = stump(-1.0f);
    private final ModelPart leftShoulder = stump(1.0f);
    private final ModelPart knee = ZombieJoints.part(List.of(LimbParts.flesh(-1.7f, -0.7f, -1.7f, 3.4f, 1.0f, 3.4f), LimbParts.bone(-0.6f, 0.0f, -0.6f, 1.2f, 1.9f, 1.2f)), Map.of(),
            PartPose.ZERO);
    private final ModelPart neck = ZombieJoints.part(List.of(LimbParts.flesh(-1.6f, -0.7f, -1.6f, 3.2f, 1.0f, 3.2f), LimbParts.bone(-0.6f, -1.9f, -0.6f, 1.2f, 1.5f, 1.2f)), Map.of(),
            PartPose.ZERO);
    private final LimbParts limbs;
    private final Shambler.Kind kind;
    private final Function<S, net.minecraft.resources.Identifier> texture;

    public ZombiePartsLayer(RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, Shambler.Kind kind, Function<S, net.minecraft.resources.Identifier> texture) {
        super(parent);
        this.limbs = new LimbParts(context);
        this.kind = kind;
        this.texture = texture;
    }

    private static ModelPart stump(float side) {
        return ZombieJoints.part(List.of(LimbParts.flesh(-1.0f, -1.6f, -1.6f, 2.0f, 3.2f, 3.2f), LimbParts.bone(side * 0.9f - 0.9f, -0.6f, -0.6f, 1.8f, 1.2f, 1.2f)), Map.of(), PartPose.ZERO);
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        ZombiePose pose = ZombiePoses.of(state);
        if (pose == null || state.isInvisible || pose.lost == 0) {
            return;
        }
        M model = this.getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        stack.pushPose();
        model.root().translateAndRotate(stack);
        if ((pose.lost & (ZombieBody.RIGHT_ARM | ZombieBody.LEFT_ARM | ZombieBody.HEAD)) != 0) {
            stack.pushPose();
            model.body.translateAndRotate(stack);
            if ((pose.lost & ZombieBody.RIGHT_ARM) != 0) {
                this.draw(this.rightShoulder, -3.7f, 2.0f, stack, collector, light, overlay, state);
            }
            if ((pose.lost & ZombieBody.LEFT_ARM) != 0) {
                this.draw(this.leftShoulder, 3.7f, 2.0f, stack, collector, light, overlay, state);
            }
            if ((pose.lost & ZombieBody.HEAD) != 0) {
                this.draw(this.neck, 0.0f, 0.0f, stack, collector, light, overlay, state);
            }
            stack.popPose();
        }
        if ((pose.lost & ZombieBody.LEGS) != 0) {
            for (ModelPart leg : new ModelPart[] {model.rightLeg, model.leftLeg}) {
                stack.pushPose();
                leg.translateAndRotate(stack);
                this.draw(this.knee, 0.0f, 5.0f, stack, collector, light, overlay, state);
                stack.popPose();
            }
        }
        if (pose.holdsArm) {
            // der eigene Arm in der rechten Hand, wie eine Keule
            stack.pushPose();
            model.rightArm.translateAndRotate(stack);
            model.rightArm.getChild("forearm").translateAndRotate(stack);
            stack.translate(0.0f, 5.0f / 16.0f, 0.0f);
            stack.rotate(Axis.XP.rotationDegrees(-78.0f));
            stack.translate(0.0f, 3.2f / 16.0f, 0.0f);
            collector.submitModelPart(this.limbs.limb(this.kind, SeveredLimb.Part.LEFT_ARM), stack, RenderTypes.entityCutout(this.texture.apply(state)), light, overlay, null);
            collector.submitModelPart(this.limbs.end(SeveredLimb.Part.LEFT_ARM), stack, LimbParts.STUMPS, light, overlay, null);
            stack.popPose();
        }
        stack.popPose();
    }

    private void draw(ModelPart part, float x, float y, PoseStack stack, SubmitNodeCollector collector, int light, int overlay, S state) {
        stack.pushPose();
        stack.translate(x / 16.0f, y / 16.0f, 0.0f);
        collector.submitModelPart(part, stack, LimbParts.STUMPS, light, overlay, null);
        stack.popPose();
    }
}
