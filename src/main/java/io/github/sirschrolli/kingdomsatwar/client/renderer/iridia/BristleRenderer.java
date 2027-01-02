package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassBristleEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Ein Dorn der Raupe: ein vierkantiger Spieß, der zur glühenden Spitze hin dünner wird. */
public class BristleRenderer extends EntityRenderer<GlassBristleEntity, BristleRenderer.State> {
    private static final RenderType SHAPE = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/iridia/dorn.png"));
    private static final float LONG = 1.7f;
    private static final float THICK = 0.13f;

    public static class State extends EntityRenderState {
        float yaw;
        float pitch;
    }

    public BristleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GlassBristleEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yaw = entity.getYRot(partialTicks);
        state.pitch = entity.getXRot(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        poses.pushPose();
        poses.translate(0.0f, 0.15f, 0.0f);
        poses.rotateDegrees(Axis.YP, state.yaw);
        poses.rotateDegrees(Axis.XP, -state.pitch);
        int light = state.lightCoords;
        collector.submitCustomGeometry(poses, SHAPE, (pose, buffer) -> {
            float z0 = -LONG * 0.6f;
            float z1 = LONG * 0.4f;
            for (int i = 0; i < 4; i++) {
                float a = (i + 0.5f) * (float) Math.PI / 2.0f;
                float b = a + (float) Math.PI / 2.0f;
                float ax = (float) Math.cos(a) * THICK;
                float ay = (float) Math.sin(a) * THICK;
                float bx = (float) Math.cos(b) * THICK;
                float by = (float) Math.sin(b) * THICK;
                float nx = (ax + bx) * 3.0f;
                float ny = (ay + by) * 3.0f;
                corner(pose, buffer, ax, ay, z0, 0.0f, 1.0f, nx, ny, light);
                corner(pose, buffer, bx, by, z0, 1.0f, 1.0f, nx, ny, light);
                corner(pose, buffer, bx * 0.06f, by * 0.06f, z1, 1.0f, 0.0f, nx, ny, light);
                corner(pose, buffer, ax * 0.06f, ay * 0.06f, z1, 0.0f, 0.0f, nx, ny, light);
            }
        });
        poses.popPose();
        super.submit(state, poses, collector, camera);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, float nx, float ny, int light) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, 0.1f);
    }
}
