package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Die Kette, an der man einen gefesselten Banditen führt (seit 3.2.4): statt des braunen Stricks zwei gekreuzte Bänder mit dem Bild der
 * Eisenkette (wie beim Kettenblock: das eine zeigt die Glieder von vorn, das andere die quer dazu), die zwischen dem Gefangenen und der
 * Hand durchhängen – so sieht man Glied um Glied, von welcher Seite man auch schaut.
 */
public final class ChainLeash {
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/block/iron_chain.png");
    private static final RenderType TYPE = RenderTypes.entityCutout(TEXTURE);
    /** Breite eines Bands; die Kette ist im Bild drei Pixel breit, ein ganzes Bild (16 Pixel) also so lang wie {@link #TILE}. */
    private static final float WIDTH = 0.11f;
    private static final float TILE = WIDTH * 16.0f / 3.0f;
    private static final int STEPS = 24;

    private ChainLeash() {}

    /** Zeichnet die Kette, wo sonst der Strick wäre. */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, EntityRenderState.LeashState leash) {
        poseStack.pushPose();
        poseStack.translate(leash.offset.x, leash.offset.y, leash.offset.z);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> build(pose, buffer, leash));
        poseStack.popPose();
    }

    private static void build(PoseStack.Pose pose, VertexConsumer buffer, EntityRenderState.LeashState leash) {
        float dx = (float) (leash.end.x - leash.start.x);
        float dy = (float) (leash.end.y - leash.start.y);
        float dz = (float) (leash.end.z - leash.start.z);
        float span = Mth.sqrt(dx * dx + dz * dz);
        // durchhängen: lose etwas mehr, je weiter die Hand ist; straff gezogen fast gerade
        float sag = leash.slack ? Mth.clamp(span * 0.12f, 0.06f, 0.5f) : 0.02f;
        Vector3f[] points = new Vector3f[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            float t = i / (float) STEPS;
            points[i] = new Vector3f(dx * t, dy * t - sag * 4.0f * t * (1.0f - t), dz * t);
        }
        // das waagrechte Band: quer zur Richtung der Kette; das andere steht senkrecht darauf (folgt der Neigung)
        Vector3f across = span > 1.0e-3f ? new Vector3f(-dz / span, 0.0f, dx / span) : new Vector3f(1.0f, 0.0f, 0.0f);
        float[] length = new float[STEPS + 1];
        for (int i = 1; i <= STEPS; i++) {
            length[i] = length[i - 1] + points[i].distance(points[i - 1]);
        }
        for (int i = 0; i < STEPS; i++) {
            Vector3f tangent = new Vector3f(points[i + 1]).sub(points[i]);
            if (tangent.lengthSquared() < 1.0e-8f) {
                continue;
            }
            tangent.normalize();
            Vector3f upright = new Vector3f(tangent).cross(across).normalize();
            ribbon(pose, buffer, leash, points[i], points[i + 1], length[i], length[i + 1], across, 0.0f, i);
            ribbon(pose, buffer, leash, points[i], points[i + 1], length[i], length[i + 1], upright, 3.0f / 16.0f, i);
        }
    }

    /**
     * Ein Stück eines Bands von {@code a} nach {@code b} (Länge entlang der Kette {@code la} bis {@code lb}); wo ein neues Bild der Kette
     * beginnt, wird es geteilt, damit jedes Viereck innerhalb eines Bilds liegt.
     */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, EntityRenderState.LeashState leash, Vector3f a, Vector3f b, float la,
            float lb, Vector3f side, float u0, int step) {
        float ca = la / TILE;
        float cb = lb / TILE;
        while (cb - ca > 1.0e-5f) {
            float tile = (float) Math.floor(ca + 1.0e-5f);
            float end = Math.min(cb, tile + 1.0f);
            float fa = (ca - la / TILE) / Math.max(cb - la / TILE, 1.0e-6f);
            float fb = (end - la / TILE) / Math.max(cb - la / TILE, 1.0e-6f);
            Vector3f pa = new Vector3f(a).lerp(b, fa);
            Vector3f pb = new Vector3f(a).lerp(b, fb);
            quad(pose, buffer, leash, pa, pb, ca - tile, end - tile, side, u0, (step + fa) / STEPS, (step + fb) / STEPS);
            ca = end;
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, EntityRenderState.LeashState leash, Vector3f a, Vector3f b, float va,
            float vb, Vector3f side, float u0, float ta, float tb) {
        float h = WIDTH * 0.5f;
        float u1 = u0 + 3.0f / 16.0f;
        int lightA = light(leash, ta);
        int lightB = light(leash, tb);
        vertex(pose, buffer, a.x - side.x * h, a.y - side.y * h, a.z - side.z * h, u0, va, lightA);
        vertex(pose, buffer, a.x + side.x * h, a.y + side.y * h, a.z + side.z * h, u1, va, lightA);
        vertex(pose, buffer, b.x + side.x * h, b.y + side.y * h, b.z + side.z * h, u1, vb, lightB);
        vertex(pose, buffer, b.x - side.x * h, b.y - side.y * h, b.z - side.z * h, u0, vb, lightB);
    }

    private static int light(EntityRenderState.LeashState leash, float t) {
        int block = (int) Mth.lerp(t, leash.startBlockLight, leash.endBlockLight);
        int sky = (int) Mth.lerp(t, leash.startSkyLight, leash.endSkyLight);
        return LightCoordsUtil.pack(block, sky);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f,
                1.0f, 0.0f);
    }
}
