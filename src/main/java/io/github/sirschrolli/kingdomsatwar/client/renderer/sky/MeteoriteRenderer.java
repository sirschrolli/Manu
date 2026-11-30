package io.github.sirschrolli.kingdomsatwar.client.renderer.sky;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.sky.MeteoriteEntity;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Der fallende Meteorit (seit 2.4.2): ein Brocken Meteoritgestein, der sich im Fall überschlägt, hell glühend (er braucht kein
 * Licht) und brennend, in einem Feuerball mit langem, leuchtendem Schweif (der zum Himmel zurückweist, woher er kam). Funken und
 * Rauch dazu streut er selbst ({@link MeteoriteEntity}). Beim Einschlag flammt ein greller Lichtblitz auf, der sich ausbreitet und
 * verlischt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class MeteoriteRenderer extends EntityRenderer<MeteoriteEntity, MeteoriteRenderer.State> {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float SIZE = 1.5f;
    /** So lang wird der Schweif höchstens (in Blöcken). */
    private static final float TAIL = 34.0f;
    private static final int HALO_SIDES = 20;
    private static final int TAIL_STEPS = 12;
    /**
     * Das Leuchten: hellt auf, was dahinter ist (wie ein Blitz), von beiden Seiten sichtbar – und es verdeckt nichts, auch sich
     * selbst nicht (so addieren sich Schein, Schweif und Kern, egal in welcher Reihenfolge).
     */
    static final RenderPipeline GLOW_PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(KingdomsAtWar.id("pipeline/meteor_glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();
    private static final RenderType GLOW = RenderType.create("kingdomsatwar_meteor_glow", RenderSetup.builder(GLOW_PIPELINE).createRenderSetup());

    public static class State extends EntityRenderState {
        public final BlockModelRenderState block = new BlockModelRenderState();
        public float spin;
        /** Wohin der Schweif zeigt (zum Himmel zurück, woher er kam) und wie lang er ist. */
        public final Vector3f back = new Vector3f(0.0f, 1.0f, 0.0f);
        public float tail;
        /** Gerade erst aufgeflammt: der Schein wächst noch. */
        public float fade;
        /** Der Lichtblitz des Einschlags: unter 0 noch im Fall, dann bis 1 (verloschen). */
        public float impact = -1.0f;
    }

    private final BlockModelResolver blockModelResolver;

    public MeteoriteRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockModelResolver = context.getBlockModelResolver();
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Sky.METEORITE_ENTITY.get(), MeteoriteRenderer::new);
    }

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(GLOW_PIPELINE);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MeteoriteEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        this.blockModelResolver.update(state.block, Sky.METEORITE.get().defaultBlockState(), EndermanRenderer.BLOCK_DISPLAY_CONTEXT);
        state.spin = entity.spin(partialTicks);
        state.lightCoords = FULL_BRIGHT;
        Vec3 back = entity.start().subtract(state.x, state.y, state.z);
        double distance = back.length();
        state.tail = (float) Math.min(TAIL, distance);
        if (distance > 1.0e-3) {
            state.back.set((float) (back.x / distance), (float) (back.y / distance), (float) (back.z / distance));
        }
        state.fade = Mth.clamp((entity.tickCount + partialTicks) / 8.0f, 0.0f, 1.0f);
        state.impact = entity.impact(partialTicks);
    }

    /** Der Schweif soll nicht verschwinden, nur weil der Brocken selbst gerade nicht im Bild ist. */
    @Override
    protected boolean affectedByCulling(MeteoriteEntity entity) {
        return false;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // nach dem Einschlag liegt der Brocken im Krater (als Block) – hier bleibt nur der Lichtblitz
        if (!state.block.isEmpty() && state.impact < 0.0f) {
            poseStack.pushPose();
            poseStack.translate(0.0f, SIZE * 0.5f, 0.0f);
            poseStack.rotate(Axis.YP.rotationDegrees(state.spin * 0.7f));
            poseStack.rotate(Axis.XP.rotationDegrees(state.spin));
            poseStack.scale(SIZE, SIZE, SIZE);
            poseStack.translate(-0.5f, -0.5f, -0.5f);
            state.block.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
        this.submitGlow(state, poseStack, collector, camera);
        super.submit(state, poseStack, collector, camera);
    }

    /**
     * Der Feuerball und der Schweif: leuchtend (sie hellen auf, was dahinter ist), immer der Kamera zugewandt. Innen weißgelb, nach
     * außen orange und rot, nach hinten verglühend.
     */
    private void submitGlow(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float fade = state.fade;
        if (fade <= 0.0f) {
            return;
        }
        Vector3f head = new Vector3f(0.0f, SIZE * 0.5f, 0.0f);
        Vector3f view = new Vector3f((float) (state.x - camera.pos.x), (float) (state.y + SIZE * 0.5f - camera.pos.y), (float) (state.z - camera.pos.z));
        if (view.lengthSquared() < 1.0e-4f) {
            return;
        }
        view.normalize();
        Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation);
        Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation);
        // quer zum Schweif, wie ihn die Kamera sieht
        Vector3f across = new Vector3f(state.back).cross(view);
        if (across.lengthSquared() < 1.0e-4f) {
            across.set(right);
        }
        across.normalize();
        Vector3f back = new Vector3f(state.back);
        // der Schein liegt ein Stück vor dem Brocken (zur Kamera hin): so glüht er selbst mit
        Vector3f glow = new Vector3f(view).mul(-1.4f).add(head);
        float impact = state.impact;
        float tail = impact < 0.0f ? state.tail : state.tail * (1.0f - impact);
        float fall = impact < 0.0f ? fade : fade * (1.0f - impact);
        collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> {
            Matrix4fc m = pose.pose();
            // ein weiter, schwacher Schein um den Schweif, dann der helle Schweif selbst
            ribbon(m, buffer, head, back, across, tail * 0.85f, 5.5f, 0.4f * fall, 0xFF7A20, 0xB02008);
            ribbon(m, buffer, head, back, across, tail, 2.2f, fall, 0xFFF0C4, 0xE04818);
            if (impact < 0.0f) {
                // der Feuerball: ein weiter orangeroter Schein, darin ein gelber und ganz innen ein weißer Kern
                halo(m, buffer, glow, right, up, 7.0f, ARGB.color(Math.round(125 * fade), 0xFF6A1A));
                halo(m, buffer, glow, right, up, 3.4f, ARGB.color(Math.round(175 * fade), 0xFFB048));
                halo(m, buffer, glow, right, up, 1.7f, ARGB.color(Math.round(255 * fade), 0xFFF6DC));
            } else {
                // der Einschlag: ein greller Blitz, der sich rasch ausbreitet und verlischt
                float left = (1.0f - impact) * (1.0f - impact);
                float grow = 1.0f - (1.0f - impact) * (1.0f - impact) * (1.0f - impact);
                halo(m, buffer, glow, right, up, 9.0f + 22.0f * grow, ARGB.color(Math.round(170 * left), 0xFF7020));
                halo(m, buffer, glow, right, up, 5.0f + 9.0f * grow, ARGB.color(Math.round(220 * left), 0xFFC060));
                halo(m, buffer, glow, right, up, 2.5f + 3.0f * grow, ARGB.color(Math.round(255 * left), 0xFFFAEA));
            }
        });
    }

    /** Eine leuchtende Scheibe: in der Mitte hell, schon bald halb so hell, am Rand verlöschend (ein weicher Schein). */
    private static void halo(Matrix4fc m, VertexConsumer buffer, Vector3f center, Vector3f right, Vector3f up, float radius, int color) {
        int middle = ARGB.color(Math.round(ARGB.alpha(color) * 0.45f), color);
        int rim = ARGB.color(0, color);
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        Vector3f d = new Vector3f();
        for (int i = 0; i < HALO_SIDES; i++) {
            float t0 = i * Mth.TWO_PI / HALO_SIDES;
            float t1 = (i + 1) * Mth.TWO_PI / HALO_SIDES;
            rimPoint(center, right, up, radius * 0.35f, t0, a);
            rimPoint(center, right, up, radius * 0.35f, t1, b);
            rimPoint(center, right, up, radius, t0, c);
            rimPoint(center, right, up, radius, t1, d);
            quad(m, buffer, center, color, a, middle, b, middle, center, color);
            quad(m, buffer, a, middle, c, rim, d, rim, b, middle);
        }
    }

    private static void rimPoint(Vector3f center, Vector3f right, Vector3f up, float radius, float angle, Vector3f out) {
        out.set(right).mul(Mth.cos(angle) * radius).add(up.x * Mth.sin(angle) * radius, up.y * Mth.sin(angle) * radius, up.z * Mth.sin(angle) * radius)
                .add(center);
    }

    /**
     * Ein Leuchtband von {@code head} aus nach {@code back}, {@code length} lang: vorn {@code width} breit, nach hinten spitz
     * zulaufend; in der Mitte hell (von Farbe {@code from} nach {@code to}), an den Rändern weich verlöschend.
     */
    private static void ribbon(Matrix4fc m, VertexConsumer buffer, Vector3f head, Vector3f back, Vector3f across, float length, float width, float alpha,
            int from, int to) {
        if (length <= 0.05f) {
            return;
        }
        Vector3f c0 = new Vector3f();
        Vector3f c1 = new Vector3f();
        Vector3f l0 = new Vector3f();
        Vector3f l1 = new Vector3f();
        Vector3f r0 = new Vector3f();
        Vector3f r1 = new Vector3f();
        for (int i = 0; i < TAIL_STEPS; i++) {
            float s0 = i / (float) TAIL_STEPS;
            float s1 = (i + 1) / (float) TAIL_STEPS;
            point(head, back, length, s0, c0);
            point(head, back, length, s1, c1);
            float h0 = width * 0.5f * (1.0f - s0);
            float h1 = width * 0.5f * (1.0f - s1);
            l0.set(across).mul(-h0).add(c0);
            r0.set(across).mul(h0).add(c0);
            l1.set(across).mul(-h1).add(c1);
            r1.set(across).mul(h1).add(c1);
            int k0 = shade(from, to, s0, alpha);
            int k1 = shade(from, to, s1, alpha);
            quad(m, buffer, l0, ARGB.color(0, k0), c0, k0, c1, k1, l1, ARGB.color(0, k1));
            quad(m, buffer, c0, k0, r0, ARGB.color(0, k0), r1, ARGB.color(0, k1), c1, k1);
        }
    }

    private static void point(Vector3f head, Vector3f back, float length, float s, Vector3f out) {
        out.set(back).mul(length * s).add(head);
    }

    /** Die Farbe des Schweifs an der Stelle {@code s} (0 vorn, 1 hinten): nach hinten röter und schwächer. */
    private static int shade(int from, int to, float s, float alpha) {
        float fall = (1.0f - s) * (1.0f - s);
        return ARGB.color(Math.round(255 * alpha * fall), ARGB.srgbLerp(Math.min(1.0f, s * 1.6f), from, to));
    }

    /** Ein Viereck (das Leuchten zeigt beide Seiten). */
    private static void quad(Matrix4fc m, VertexConsumer buffer, Vector3f a, int ca, Vector3f b, int cb, Vector3f c, int cc, Vector3f d, int cd) {
        buffer.addVertex(m, a.x, a.y, a.z).setColor(ca);
        buffer.addVertex(m, b.x, b.y, b.z).setColor(cb);
        buffer.addVertex(m, c.x, c.y, c.z).setColor(cc);
        buffer.addVertex(m, d.x, d.y, d.z).setColor(cd);
    }
}
