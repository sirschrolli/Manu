package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.festival.fair.HorseshoeEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Ein Hufeisen im Flug und wie es liegt (seit 2.0). */
public class HorseshoeRenderer extends EntityRenderer<HorseshoeEntity, HorseshoeRenderer.State> {
    /** So schnell dreht es sich im Flug (Grad je Tick). */
    private static final float SPIN = 21.0f;

    public static class State extends EntityRenderState {
        public ItemStackRenderState item = new ItemStackRenderState();
        public float spin;
        public float tilt;
    }

    private final ItemModelResolver items;

    public HorseshoeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.15f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(HorseshoeEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.item = FairParts.part(this.items, "horseshoe", entity.level());
        float age = entity.tickCount - entity.lain + (entity.lies() ? 0.0f : partialTicks);
        state.spin = age * SPIN + entity.getId() * 47.0f;
        float lain = entity.lain + partialTicks;
        state.tilt = entity.lies() ? lain < 8.0f ? 14.0f * (float) Math.cos(lain * 1.3f) * (1.0f - lain / 8.0f) : 0.0f : 12.0f;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0f, 0.03f, 0.0f);
        poseStack.rotate(Axis.YP.rotationDegrees(state.spin));
        poseStack.rotate(Axis.XP.rotationDegrees(state.tilt));
        poseStack.scale(0.5f, 0.5f, 0.5f);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
