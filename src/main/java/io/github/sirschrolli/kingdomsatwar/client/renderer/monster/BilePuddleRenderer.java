package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.BilePuddle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Eine Pfütze aus Galle (seit 2.0): zwei Schichten, die gegeneinander wabern; am Ende trocknet sie ein. */
public class BilePuddleRenderer extends EntityRenderer<BilePuddle, BilePuddleRenderer.State> {
    private static final RenderType POOL = RenderTypes.entityTranslucent(KingdomsAtWar.id("textures/entity/undead/galle.png"));

    public static final class State extends EntityRenderState {
        int color;
        float yaw;
        float spread;
        float strength;
        float age;
    }

    public BilePuddleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BilePuddle entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.color = entity.color();
        state.yaw = entity.getYRot();
        state.spread = entity.spread(partialTicks);
        state.strength = entity.strength(partialTicks);
        state.age = entity.tickCount + partialTicks;
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.strength <= 0.0f) {
            return;
        }
        for (int layer = 0; layer < 2; layer++) {
            stack.pushPose();
            stack.translate(0.0f, 0.018f + layer * 0.014f, 0.0f);
            stack.rotate(Axis.YP.rotationDegrees(state.yaw + layer * 137.0f));
            float wave = 1.0f + 0.03f * Mth.sin(state.age * 0.17f + layer * 2.1f);
            // zuletzt zieht sie sich zusammen
            float size = BilePuddle.RADIUS * 2.0f * state.spread * wave * (layer == 0 ? 1.08f : 0.8f) * (0.8f + 0.2f * state.strength);
            stack.scale(size, 1.0f, size);
            int alpha = Math.round((layer == 0 ? 225.0f : 170.0f) * state.strength);
            int color = ARGB.color(alpha, layer == 0 ? ARGB.srgbLerp(0.18f, 0xFF000000 | state.color, 0xFF1A1A08) : ARGB.srgbLerp(0.28f, 0xFF000000 | state.color, 0xFFF4F0A0));
            int light = state.lightCoords;
            collector.order(layer).submitCustomGeometry(stack, POOL, (pose, buffer) -> {
                vertex(buffer, pose, -0.5f, -0.5f, 0.0f, 0.0f, color, light);
                vertex(buffer, pose, -0.5f, 0.5f, 0.0f, 1.0f, color, light);
                vertex(buffer, pose, 0.5f, 0.5f, 1.0f, 1.0f, color, light);
                vertex(buffer, pose, 0.5f, -0.5f, 1.0f, 0.0f, color, light);
            });
            stack.popPose();
        }
        super.submit(state, stack, collector, camera);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float z, float u, float v, int color, int light) {
        buffer.addVertex(pose, x, 0.0f, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
