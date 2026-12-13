package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.IceChunk;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Ein Eisbrocken (3.4.3): ein Klotz Packeis – über dem Kopf des Yetis ruhig, im Flug überschlägt er sich; die Brocken aus der Hand eines
 * Spielers sind klein und wirbeln schneller.
 */
public class IceChunkRenderer extends EntityRenderer<IceChunk, IceChunkRenderer.State> {
    public static class State extends EntityRenderState {
        public final BlockModelRenderState block = new BlockModelRenderState();
        public float spin;
        public float size;
    }

    private final BlockModelResolver blockModelResolver;

    public IceChunkRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockModelResolver = context.getBlockModelResolver();
        this.shadowRadius = 0.35f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(IceChunk entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        this.blockModelResolver.update(state.block, entity.blockState(), EndermanRenderer.BLOCK_DISPLAY_CONTEXT);
        state.spin = entity.spin(partialTicks);
        state.size = entity.isSmall() ? 0.42f : 0.8f;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.block.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.0f, state.size * 0.5f, 0.0f);
            poseStack.rotate(Axis.YP.rotationDegrees(state.spin * 0.7f + 25.0f));
            poseStack.rotate(Axis.XP.rotationDegrees(state.spin));
            poseStack.rotate(Axis.ZP.rotationDegrees(12.0f));
            poseStack.scale(state.size, state.size * 0.82f, state.size);
            poseStack.translate(-0.5f, -0.5f, -0.5f);
            state.block.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }
}
