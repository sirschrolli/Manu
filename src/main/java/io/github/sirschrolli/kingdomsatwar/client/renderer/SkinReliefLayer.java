package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.SkinRelief.Limb;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Zeichnet die zweite Hautschicht der Soldaten, Banditen, Piraten, Bürger und Reisenden aus der Nähe als Relief (seit 2.0, siehe {@link SkinRelief}). */
public class SkinReliefLayer<S extends HumanoidRenderState & ReliefState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    /** Bis hierher (Blöcke) sieht man das Relief höchstens – und so viele Leute mit Relief stehen höchstens in einem Bild (bei mehr rückt die Grenze heran). */
    private static final double FAR = 24.0;
    private static final double NEAR = 5.0;
    private static final int MANY = 22;

    private static double reach = FAR;
    private static int shown;

    public SkinReliefLayer(RenderLayerParent<S, M> renderer) {
        super(renderer);
    }

    /** Ist er nah genug (und seine Haut eine, die ein Relief hat)? Beim Auslesen seines Zustands zu fragen. */
    public static <S extends HumanoidRenderState & ReliefState> boolean wanted(S state) {
        Identifier texture = state.reliefTexture();
        if (texture == null || state.isInvisible || state.isBaby || state.distanceToCameraSq > reach * reach || !SkinRelief.has(texture)) {
            return false;
        }
        shown++;
        return true;
    }

    /** Ein Bürger, Dorfbewohner oder Reisender: Unter der Gugel bleibt der Leib flach (sie liegt eng an). Zuletzt beim Auslesen seines Zustands. */
    public static void dress(CitizenRenderState state) {
        state.relief = !wanted(state) ? 0 : (state.parts & CitizenModel.HOOD) != 0 ? ReliefState.ALL & ~ReliefState.BODY : ReliefState.ALL;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        Identifier texture = state.reliefTexture();
        if (state.relief() != 0 && texture != null && !state.isInvisible) {
            draw(this.getParentModel(), texture, false, poseStack, collector, light, state);
        }
    }

    /** Ein Relief über dem Modell ({@code sash}: ein Abzeichen, das über allem liegt). */
    static <S extends HumanoidRenderState & ReliefState> void draw(HumanoidModel<S> model, Identifier texture, boolean sash, PoseStack poseStack, SubmitNodeCollector collector,
            int light, S state) {
        model.setupAnim(state);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        for (Limb limb : Limb.values()) {
            if (!ReliefState.raised(state.relief(), limb)) {
                continue;
            }
            float[] mesh = SkinRelief.of(texture, limb, sash);
            if (mesh.length == 0) {
                continue;
            }
            ModelPart part = switch (limb) {
                case HEAD -> model.head;
                case BODY -> model.body;
                case RIGHT_ARM -> model.rightArm;
                case LEFT_ARM -> model.leftArm;
                case RIGHT_LEG -> model.rightLeg;
                case LEFT_LEG -> model.leftLeg;
            };
            poseStack.pushPose();
            part.translateAndRotate(poseStack);
            collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(texture), (pose, buffer) -> emit(pose, buffer, mesh, light, overlay));
            poseStack.popPose();
        }
    }

    /** Ein neues Bild: Waren es im letzten zu viele, rückt die Grenze heran, sonst langsam wieder hinaus. */
    @EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
    static final class Frames {
        private Frames() {}

        @SubscribeEvent
        static void onFrame(RenderFrameEvent.Pre event) {
            reach = shown > MANY ? Math.max(NEAR, reach * 0.93) : shown < MANY - 4 ? Math.min(FAR, reach + 0.1) : reach;
            shown = 0;
        }
    }

    private static void emit(PoseStack.Pose pose, VertexConsumer buffer, float[] mesh, int light, int overlay) {
        for (int i = 0; i < mesh.length; i += 8) {
            buffer.addVertex(pose, mesh[i], mesh[i + 1], mesh[i + 2]).setColor(-1).setUv(mesh[i + 3], mesh[i + 4]).setOverlay(overlay).setLight(light)
                    .setNormal(pose, mesh[i + 5], mesh[i + 6], mesh[i + 7]);
        }
    }
}
