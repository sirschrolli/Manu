package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/** Ein einzelner gläserner Falter, der angreift. */
public class FlitterRenderer extends EntityRenderer<GlassFlitterEntity, FlitterRenderer.State> {
    public static class State extends EntityRenderState {
        float yaw;
        float pitch;
        int tint;
        int seed;
    }

    public FlitterRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.25f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GlassFlitterEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yaw = entity.getYRot(partialTicks) * Mth.DEG_TO_RAD;
        double rise = entity.getY() - entity.yo;
        double flat = Math.sqrt(Mth.square(entity.getX() - entity.xo) + Mth.square(entity.getZ() - entity.zo));
        state.pitch = (float) Mth.clamp(Mth.atan2(rise, flat + 0.05) * 0.6, -0.9, 0.9);
        state.tint = entity.tint();
        state.seed = entity.getId();
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        float beat = state.ageInTicks * 1.5f + state.seed * 1.9f;
        float wings = 0.35f + 0.95f * Mth.sin(beat);
        float bob = 0.30f - 0.09f * Mth.sin(beat - 0.7f);
        collector.submitCustomGeometry(poses, Flock.SHAPE,
                (pose, buffer) -> Flock.butterfly(pose, buffer, 0.0f, bob, 0.0f, state.yaw, state.pitch, wings, 0.52f, state.tint, state.lightCoords, -1));
        super.submit(state, poses, collector, camera);
    }
}
