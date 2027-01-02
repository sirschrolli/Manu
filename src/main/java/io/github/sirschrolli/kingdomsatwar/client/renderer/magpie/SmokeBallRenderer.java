package io.github.sirschrolli.kingdomsatwar.client.renderer.magpie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.magpie.SmokeBallEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** Eine Rauchkugel im Flug (seit 2.0): Sie überschlägt sich. */
public class SmokeBallRenderer extends EntityRenderer<SmokeBallEntity, SmokeBallRenderer.State> {
    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public float spin;
    }

    private final ItemModelResolver items;

    public SmokeBallRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.12f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SmokeBallEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.spin = (entity.tickCount + partialTicks) * 23.0f + entity.getId() * 47.0f;
        this.items.updateForTopItem(state.item, entity.getItem(), ItemDisplayContext.NONE, entity.level(), null, 0);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        stack.translate(0.0f, 0.12f, 0.0f);
        stack.rotate(Axis.YP.rotationDegrees(state.spin * 0.4f));
        stack.rotate(Axis.XP.rotationDegrees(state.spin));
        stack.scale(0.36f, 0.36f, 0.36f);
        state.item.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }
}
