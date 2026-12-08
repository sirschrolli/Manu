package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Farbiges Leuchten ohne Bild (seit 2.4.2 für den Meteoriten, seit 2.4.3 auch für die Lichterketten der Dorffeste): hellt auf, was
 * dahinter ist (wie ein Blitz), ist von beiden Seiten sichtbar und verdeckt nichts, auch sich selbst nicht – so addieren sich Schein
 * und Kern, egal in welcher Reihenfolge sie gezeichnet werden. Dazu leuchtende Scheiben, die der Kamera zugewandt sind. (Leuchten
 * mit Bild: {@link io.github.sirschrolli.kingdomsatwar.client.renderer.sky.GlowRenderTypes}.)
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ColorGlow {
    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(KingdomsAtWar.id("pipeline/color_glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();
    public static final RenderType GLOW = RenderType.create("kingdomsatwar_color_glow", RenderSetup.builder(PIPELINE).createRenderSetup());

    private ColorGlow() {}

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    /**
     * Eine leuchtende Scheibe um {@code center}, in der Ebene von {@code right} und {@code up} (meist der Kamera zugewandt): in
     * der Mitte hell, schon bald halb so hell, am Rand verlöschend – ein weicher Schein.
     */
    public static void halo(Matrix4fc m, VertexConsumer buffer, Vector3f center, Vector3f right, Vector3f up, float radius, int color, int sides) {
        int middle = ARGB.color(Math.round(ARGB.alpha(color) * 0.45f), color);
        int rim = ARGB.color(0, color);
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        Vector3f d = new Vector3f();
        for (int i = 0; i < sides; i++) {
            float t0 = i * Mth.TWO_PI / sides;
            float t1 = (i + 1) * Mth.TWO_PI / sides;
            rim(center, right, up, radius * 0.35f, t0, a);
            rim(center, right, up, radius * 0.35f, t1, b);
            rim(center, right, up, radius, t0, c);
            rim(center, right, up, radius, t1, d);
            quad(m, buffer, center, color, a, middle, b, middle, center, color);
            quad(m, buffer, a, middle, c, rim, d, rim, b, middle);
        }
    }

    private static void rim(Vector3f center, Vector3f right, Vector3f up, float radius, float angle, Vector3f out) {
        float cos = Mth.cos(angle) * radius;
        float sin = Mth.sin(angle) * radius;
        out.set(center.x + right.x * cos + up.x * sin, center.y + right.y * cos + up.y * sin, center.z + right.z * cos + up.z * sin);
    }

    /** Ein Viereck (das Leuchten zeigt beide Seiten). */
    public static void quad(Matrix4fc m, VertexConsumer buffer, Vector3f a, int ca, Vector3f b, int cb, Vector3f c, int cc, Vector3f d, int cd) {
        buffer.addVertex(m, a.x, a.y, a.z).setColor(ca);
        buffer.addVertex(m, b.x, b.y, b.z).setColor(cb);
        buffer.addVertex(m, c.x, c.y, c.z).setColor(cc);
        buffer.addVertex(m, d.x, d.y, d.z).setColor(cd);
    }
}
