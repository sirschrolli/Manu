package io.github.sirschrolli.kingdomsatwar.client.renderer.iridia;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.iridia.PetalWhirlEntity;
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
import net.minecraft.world.phys.AABB;

/**
 * Der Wirbelsturm aus Blütenblättern: hunderte Blätter auf ihren Bahnen, unten eng, oben weit, jedes dreht sich um sich selbst; dazwischen ein durchsichtiger Trichter aus Wind.
 * Wo jedes Blatt ist, folgt allein aus der Zeit und seiner Nummer.
 */
public class PetalWhirlRenderer extends EntityRenderer<PetalWhirlEntity, PetalWhirlRenderer.State> {
    private static final RenderType PETALS = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/iridia/bluete.png"));
    private static final RenderType WIND = RenderTypes.entityTranslucentEmissive(KingdomsAtWar.id("textures/entity/iridia/wind.png"));
    private static final int COUNT = 230;
    private static final int KINDS = 5;

    public static class State extends EntityRenderState {
        float grown;
        int seed;
    }

    public PetalWhirlRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(PetalWhirlEntity entity, float partialTicks) {
        return new AABB(entity.position(), entity.position()).inflate(6.0, 1.0, 6.0).expandTowards(0.0, PetalWhirlEntity.HEIGHT + 2.0, 0.0);
    }

    @Override
    public void extractRenderState(PetalWhirlEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.grown = entity.grown(partialTicks);
        state.seed = entity.getId();
    }

    /** Wie weit der Trichter in dieser Höhe (0 bis 1) ist. */
    private static float wide(float h) {
        return 0.55f + 2.9f * h * (0.55f + 0.45f * h);
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.grown > 0.01f) {
            collector.submitCustomGeometry(poses, PETALS, (pose, buffer) -> petals(state, pose, buffer));
            collector.order(1).submitCustomGeometry(poses, WIND, (pose, buffer) -> wind(state, pose, buffer));
        }
        super.submit(state, poses, collector, camera);
    }

    private static void petals(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        float t = state.ageInTicks;
        int shown = Math.round(COUNT * Math.min(1.0f, state.grown * 1.3f));
        float tall = (float) PetalWhirlEntity.HEIGHT * (0.35f + 0.65f * state.grown);
        for (int i = 0; i < shown; i++) {
            float speed = 0.010f + 0.012f * Flock.dice(i, 1);
            float h = Mth.frac(Flock.dice(i, 2) + t * speed);
            float out = wide(h) * (0.72f + 0.42f * Flock.dice(i, 3)) * (0.4f + 0.6f * state.grown);
            float a = Flock.dice(i, 4) * Mth.TWO_PI + t * (0.52f - 0.26f * h) + state.seed;
            float lean = Mth.sin(t * 0.07f + h * 3.0f + state.seed) * 0.55f * h;
            float x = Mth.cos(a) * out + lean;
            float z = Mth.sin(a) * out + lean * 0.6f;
            float y = h * tall + 0.1f;
            float size = (0.16f + 0.15f * Flock.dice(i, 5)) * Math.min(1.0f, Math.min(h * 9.0f, (1.0f - h) * 7.0f));
            float spin = t * (0.3f + 0.5f * Flock.dice(i, 6)) + i;
            float roll = t * (0.2f + 0.3f * Flock.dice(i, 7)) + i * 2.0f;
            // die Ebene des Blatts: läuft mit dem Wind und taumelt dabei
            float ax = -Mth.sin(a) * Mth.cos(roll) + Mth.cos(a) * Mth.sin(roll) * 0.5f;
            float ay = Mth.sin(roll) * 0.8f;
            float az = Mth.cos(a) * Mth.cos(roll) + Mth.sin(a) * Mth.sin(roll) * 0.5f;
            float bx = Mth.cos(a) * Mth.cos(spin);
            float by = Mth.sin(spin);
            float bz = Mth.sin(a) * Mth.cos(spin);
            int kind = (int) (Flock.dice(i, 8) * KINDS);
            float u0 = kind / (float) KINDS;
            float u1 = u0 + 1.0f / KINDS;
            quad(pose, buffer, x, y, z, ax * size * 1.35f, ay * size * 1.35f, az * size * 1.35f, bx * size, by * size, bz * size, u0, u1, state.lightCoords);
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float u0, float u1, int light) {
        corner(pose, buffer, x - ax - bx, y - ay - by, z - az - bz, u0, 0.0f, light, -1);
        corner(pose, buffer, x - ax + bx, y - ay + by, z - az + bz, u1, 0.0f, light, -1);
        corner(pose, buffer, x + ax + bx, y + ay + by, z + az + bz, u1, 1.0f, light, -1);
        corner(pose, buffer, x + ax - bx, y + ay - by, z + az - bz, u0, 1.0f, light, -1);
    }

    private static void wind(State state, PoseStack.Pose pose, VertexConsumer buffer) {
        float t = state.ageInTicks;
        float tall = (float) PetalWhirlEntity.HEIGHT * (0.35f + 0.65f * state.grown);
        int around = 18;
        int up = 9;
        for (int layer = 0; layer < 2; layer++) {
            float turn = t * (layer == 0 ? 0.34f : 0.22f) + layer * 1.7f;
            float scale = (layer == 0 ? 0.82f : 1.08f) * (0.4f + 0.6f * state.grown);
            for (int j = 0; j < up; j++) {
                float h0 = j / (float) up;
                float h1 = (j + 1) / (float) up;
                int alpha0 = alpha(h0, state.grown);
                int alpha1 = alpha(h1, state.grown);
                // der ganze Trichter dreht sich und ist in sich verdreht; sein Bild liegt dreimal ringsum
                float s0 = turn - h0 * 1.9f;
                float s1 = turn - h1 * 1.9f;
                for (int i = 0; i < around; i++) {
                    float a0 = i * Mth.TWO_PI / around;
                    float a1 = (i + 1) * Mth.TWO_PI / around;
                    float u0 = i % 6 / 6.0f;
                    float u1 = (i % 6 + 1) / 6.0f;
                    side(pose, buffer, a0 + s0, h0, scale, tall, t, state.seed, u0, h0, alpha0);
                    side(pose, buffer, a1 + s0, h0, scale, tall, t, state.seed, u1, h0, alpha0);
                    side(pose, buffer, a1 + s1, h1, scale, tall, t, state.seed, u1, h1, alpha1);
                    side(pose, buffer, a0 + s1, h1, scale, tall, t, state.seed, u0, h1, alpha1);
                }
            }
        }
    }

    private static int alpha(float h, float grown) {
        return ARGB.color(Math.round(105.0f * grown * Mth.clamp(h * 6.0f, 0.0f, 1.0f) * Mth.clamp((1.0f - h) * 2.6f, 0.0f, 1.0f)), 0xFFE6F4);
    }

    private static void side(PoseStack.Pose pose, VertexConsumer buffer, float a, float h, float scale, float tall, float t, int seed, float u, float v, int color) {
        float out = wide(h) * scale;
        float lean = Mth.sin(t * 0.07f + h * 3.0f + seed) * 0.55f * h;
        corner(pose, buffer, Mth.cos(a) * out + lean, h * tall, Mth.sin(a) * out + lean * 0.6f, u, v, 0xF000F0, color);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, int color) {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
