package io.github.sirschrolli.kingdomsatwar.client.temple;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.temple.RollingBoulderEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/**
 * Der rollende Felsen: eine Kugel aus Blöcken – sieben Schichten, jede ein abgerundetes Achteck –, über und über Sandstein mit Rissen
 * und einem eingemeißelten Ring. Sie dreht sich so schnell, wie sie rollt (die Strecke durch den Halbmesser).
 *
 * <p>Jede Fläche nimmt ihren Ausschnitt der Textur aus ihrer Lage (wie von außen projiziert); so passen die Stufen der Kugel
 * zueinander, und übereinanderliegende Flächen zeigen dasselbe Bild.
 */
public class RollingBoulderRenderer extends EntityRenderer<RollingBoulderEntity, RollingBoulderRenderer.State> {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/temple/rolling_boulder.png");
    private static final RenderType TYPE = RenderTypes.entityCutout(TEXTURE);
    private static final float R = (float) RollingBoulderEntity.RADIUS;
    private static final int LAYERS = 7;
    /** Die Schichten: Mitte, halbe Dicke und Halbmesser (vorab berechnet). */
    private static final float[][] DISCS = discs();

    public static class State extends EntityRenderState {
        float roll;
        Direction direction = Direction.NORTH;
    }

    public RollingBoulderRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.3f;
        this.shadowStrength = 0.8f;
    }

    private static float[][] discs() {
        float[][] discs = new float[LAYERS][];
        float thick = 2.0f * R / LAYERS;
        for (int i = 0; i < LAYERS; i++) {
            float y0 = -R + thick * i;
            float y1 = y0 + thick;
            float mid = (y0 + y1) / 2.0f;
            // der Halbmesser der Schicht: etwas mehr als auf ihrer Mitte (sonst wirkt sie mager)
            float r = (float) Math.sqrt(Math.max(0.0, R * R - mid * mid)) * 1.04f;
            discs[i] = new float[] {y0, y1, Math.min(R, r)};
        }
        return discs;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RollingBoulderEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.roll = entity.roll(partialTicks);
        state.direction = entity.direction();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.0f, R, 0.0f);
        Direction d = state.direction;
        // um die waagerechte Achse quer zur Rollrichtung (oben läuft nach vorn)
        pose.rotate(new Quaternionf().rotateAxis(state.roll, d.getStepZ(), 0.0f, -d.getStepX()));
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, TYPE, (p, buffer) -> {
            for (float[] disc : DISCS) {
                float y0 = disc[0];
                float y1 = disc[1];
                float r = disc[2];
                float a = r * 0.56f;
                float c = r * 0.84f;
                box(buffer, p, light, -r, y0, -a, r, y1, a);
                box(buffer, p, light, -a, y0, -r, a, y1, r);
                box(buffer, p, light, -c, y0, -c, c, y1, c);
            }
        });
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    /** Ein Quader; jede Fläche zeigt den Teil der Textur, der dort liegt (von außen auf die Kugel projiziert). */
    private static void box(VertexConsumer buffer, PoseStack.Pose pose, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
        // vorn (-z) und hinten (+z): x und y
        quad(buffer, pose, light, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0, 0, -1, 'z');
        quad(buffer, pose, light, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, 0, 0, 1, 'z');
        // links (-x) und rechts (+x): z und y
        quad(buffer, pose, light, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1, 0, 0, 'x');
        quad(buffer, pose, light, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0, 'x');
        // oben und unten: x und z
        quad(buffer, pose, light, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, 'y');
        quad(buffer, pose, light, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, 'y');
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, int light, float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz, char normal) {
        vertex(buffer, pose, light, ax, ay, az, nx, ny, nz, normal);
        vertex(buffer, pose, light, bx, by, bz, nx, ny, nz, normal);
        vertex(buffer, pose, light, cx, cy, cz, nx, ny, nz, normal);
        vertex(buffer, pose, light, dx, dy, dz, nx, ny, nz, normal);
    }

    /** Die Textur deckt die Kugel einmal ab (−R … R auf 0 … 1), je Blickachse aus den beiden anderen Koordinaten. */
    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int light, float x, float y, float z, float nx, float ny, float nz,
            char normal) {
        float s = 0.5f / R;
        float u;
        float v;
        switch (normal) {
            case 'x' -> {
                u = z * s + 0.5f;
                v = 0.5f - y * s;
            }
            case 'y' -> {
                u = x * s + 0.5f;
                v = z * s + 0.5f;
            }
            default -> {
                u = x * s + 0.5f;
                v = 0.5f - y * s;
            }
        }
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
