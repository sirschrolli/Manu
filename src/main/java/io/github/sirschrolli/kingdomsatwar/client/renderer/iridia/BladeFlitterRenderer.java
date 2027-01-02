package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.iridia.BladeFlitterEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/** Ein Falter aus der Schuppenklinge: dieselben gläsernen Flügel wie in Iridias Gefolge, nur kleiner. */
public class BladeFlitterRenderer extends EntityRenderer<BladeFlitterEntity, BladeFlitterRenderer.State> {
    public static class State extends EntityRenderState {
        float yaw;
        int tint;
        int seed;
    }

    public BladeFlitterRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BladeFlitterEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yaw = entity.getYRot(partialTicks) * Mth.DEG_TO_RAD;
        state.tint = entity.tint();
        state.seed = entity.getId();
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        float beat = state.ageInTicks * 1.7f + state.seed * 1.9f;
        float wings = 0.35f + 0.95f * Mth.sin(beat);
        float size = 0.30f * Math.min(1.0f, (state.ageInTicks + 1.0f) / 5.0f);
        collector.submitCustomGeometry(poses, Flock.SHAPE, (pose, buffer) -> Flock.butterfly(pose, buffer, 0.0f, 0.1f - 0.05f * Mth.sin(beat - 0.7f), 0.0f, state.yaw, 0.1f, wings, size, state.tint, 0xF000F0, -1));
        super.submit(state, poses, collector, camera);
    }
}
