package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.GlassFlitterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.LiftSwarmEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Hunderte Falter auf einmal: Sie strömen herbei, kreisen um ihr Opfer, schließen sich um es und heben es empor; lassen sie los, stieben sie auseinander. Ruft Iridia jemanden auf
 * ihre Wiese, umkreisen sie ihn, während er schrumpft – und folgen ihm in die Winzigkeit.
 */
public class LiftSwarmRenderer extends EntityRenderer<LiftSwarmEntity, LiftSwarmRenderer.State> {
    private static final int COUNT = 260;

    public static class State extends EntityRenderState {
        float loose;
        boolean call;
        int seed;
    }

    public LiftSwarmRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(LiftSwarmEntity entity, float partialTicks) {
        return new AABB(entity.position(), entity.position()).inflate(14.0);
    }

    @Override
    public void extractRenderState(LiftSwarmEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        int loose = entity.loose();
        state.loose = loose == 0 ? -1.0f : state.ageInTicks - loose;
        state.call = entity.calling();
        state.seed = entity.getId();
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poses, Flock.SHAPE, (pose, buffer) -> flock(state, pose, buffer));
        super.submit(state, poses, collector, camera);
    }

    /** Wo Falter {@code i} zur Zeit {@code t} ist (vom Ort des Schwarms aus). */
    private static void at(State state, int i, float t, float[] out) {
        float d1 = Flock.dice(i, 1);
        float d2 = Flock.dice(i, 2);
        float d3 = Flock.dice(i, 3);
        float a = d1 * Mth.TWO_PI + t * (0.20f + 0.10f * d2) * (i % 7 == 0 ? -0.6f : 1.0f);
        float radius;
        float height;
        if (state.call) {
            // ein Wirbel, der enger wird und ihm in die Winzigkeit folgt
            float k = Mth.clamp(t / 30.0f, 0.0f, 1.0f);
            float small = Mth.clamp((t - 18.0f) / 66.0f, 0.0f, 1.0f);
            small = small * small * (3.0f - 2.0f * small);
            radius = Mth.lerp(k * (2.0f - k), 13.0f, 1.1f + 1.5f * d3) * Mth.lerp(small, 1.0f, 0.16f);
            height = Mth.lerp(k, 4.0f + 5.0f * d2, 0.1f + 2.3f * d2) * Mth.lerp(small, 1.0f, 0.14f);
        } else {
            float gather = Mth.clamp(t / (LiftSwarmEntity.GATHERS * 0.72f), 0.0f, 1.0f);
            gather = gather * (2.0f - gather);
            float close = Mth.clamp((t - LiftSwarmEntity.GATHERS + 7.0f) / 9.0f, 0.0f, 1.0f);
            close = close * close * (3.0f - 2.0f * close);
            float ring = (float) LiftSwarmEntity.RADIUS * (0.84f + 0.26f * d3);
            // erst der Kreis am Boden …
            radius = Mth.lerp(gather, 15.0f + 6.0f * d3, ring);
            height = Mth.lerp(gather, 6.0f + 5.0f * d2, 0.15f + 1.5f * d2 * d2);
            // … dann eine Kugel um ihr Opfer
            float lat = (d2 * 2.0f - 1.0f) * 1.3f;
            radius = Mth.lerp(close, radius, (1.05f + 0.75f * d3) * Mth.cos(lat));
            height = Mth.lerp(close, height, 1.0f + (1.05f + 0.75f * d3) * Mth.sin(lat));
        }
        if (state.loose >= 0.0f) {
            float s = state.loose / LiftSwarmEntity.SCATTERS;
            radius += s * (7.0f + 9.0f * d3);
            height += s * (2.0f + 7.0f * d2);
        }
        float wob = t * 0.5f + i * 1.3f;
        out[0] = Mth.cos(a) * radius + Mth.sin(wob) * 0.14f;
        out[1] = height + Mth.sin(wob * 1.4f) * 0.12f;
        out[2] = Mth.sin(a) * radius + Mth.cos(wob * 0.9f) * 0.14f;
    }

    private static void flock(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        float t = state.ageInTicks;
        float[] now = new float[3];
        float[] soon = new float[3];
        float fade = state.loose < 0.0f ? 1.0f : Mth.clamp(1.0f - state.loose / LiftSwarmEntity.SCATTERS, 0.0f, 1.0f);
        float tiny = state.call ? Mth.lerp(Mth.clamp((t - 18.0f) / 66.0f, 0.0f, 1.0f), 1.0f, 0.24f) : 1.0f;
        for (int i = 0; i < COUNT; i++) {
            at(state, i, t, now);
            at(state, i, t + 0.6f, soon);
            float dx = soon[0] - now[0];
            float dy = soon[1] - now[1];
            float dz = soon[2] - now[2];
            float yaw = (float) -Mth.atan2(dx, dz);
            float pitch = (float) Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz) + 1.0e-3) * 0.6f;
            float wings = 0.3f + 1.0f * Mth.sin(t * (1.3f + 0.5f * Flock.dice(i, 4)) + i * 2.3f);
            float size = (0.20f + 0.13f * Flock.dice(i, 5)) * tiny * Math.min(1.0f, fade * 1.6f);
            Flock.butterfly(pose, buffer, now[0], now[1], now[2], yaw, pitch, wings, size, (int) (Flock.dice(i, 6) * GlassFlitterEntity.TINTS), state.lightCoords, -1);
        }
    }
}
