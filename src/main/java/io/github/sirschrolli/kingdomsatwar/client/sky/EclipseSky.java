package io.github.sirschrolli.kingdomsatwar.client.sky;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.EclipsePayload;
import io.github.sirschrolli.kingdomsatwar.sky.Eclipse;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Die Sonnenfinsternis am Himmel (seit 3.7.0): Ein dunkler Mond schiebt sich schräg über die Sonne – gezeichnet wird nur, wo er sie
 * verdeckt, vor dem hellen Himmel bleibt er unsichtbar –, bis nur noch eine Ecke leuchtet (der „Diamantring“, ein Funkeln) und sie ganz
 * verschwindet. Dann steht um die schwarze Sonne die Korona: ein bleicher Schein und feine Strahlen. Dunkel werden Himmel und Welt durch
 * die Umgebungswerte ({@link Eclipse#addLayers}); ob heute eine Finsternis ist, sagt der Server ({@link EclipsePayload}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class EclipseSky {
    /** Halbe Größe des hellen Kerns der Sonne bei Abstand 100 (ihr Bild ist 60 groß, der Kern ein Viertel davon). */
    private static final float CORE = 7.5f;
    /** Halbe Größe des Monds davor – etwas größer, damit er sie eine ganze Weile verdeckt. */
    private static final float MOON = 9.5f;
    private static final float CORONA = 30.0f;

    /** Deckt zu, was dahinter ist (der Mond vor der Sonne) – aus Dreiecken, beide Seiten. */
    static final RenderPipeline SHADE = RenderPipelines.SUNRISE_SUNSET.toBuilder()
            .withLocation(KingdomsAtWar.id("pipeline/eclipse_shade"))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private record Shape(GpuBuffer buffer, int vertices) {}

    private static @Nullable Shape quad;
    private static @Nullable Shape glow;
    private static @Nullable Shape rays;
    private static @Nullable Shape sparkle;

    private EclipseSky() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(EclipsePayload.TYPE, (payload, context) -> Eclipse.clientDay = payload.day());
    }

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(SHADE);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        Eclipse.clientDay = -1L;
    }

    /** Wo der Mond zu dieser Tageszeit vor der Sonne steht (seine Mitte, in beiden Richtungen gleich weit von ihrer – er zieht schräg). */
    static float moonOffset(float t) {
        float touch = CORE + MOON;
        float cover = MOON - CORE;
        if (t < Eclipse.TOTAL_START) {
            return Mth.lerp(Mth.clamp((t - Eclipse.PARTIAL_START) / (Eclipse.TOTAL_START - Eclipse.PARTIAL_START), 0.0f, 1.0f), -touch, -cover);
        }
        if (t < Eclipse.TOTAL_END) {
            return Mth.lerp((t - Eclipse.TOTAL_START) / (Eclipse.TOTAL_END - Eclipse.TOTAL_START), -cover, cover);
        }
        return Mth.lerp(Mth.clamp((t - Eclipse.TOTAL_END) / (Eclipse.PARTIAL_END - Eclipse.TOTAL_END), 0.0f, 1.0f), cover, touch);
    }

    @SubscribeEvent
    static void afterSky(RenderLevelStageEvent.AfterSky event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return;
        }
        float coverage = Eclipse.coverage(level);
        if (coverage <= 0.0f) {
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float clear = 1.0f - level.getRainLevel(partial);
        if (clear <= 0.01f) {
            return;
        }
        if (quad == null) {
            build();
        }
        var probe = minecraft.gameRenderer.mainCamera().attributeProbe();
        float sunAngle = probe.getValue(EnvironmentAttributes.SUN_ANGLE, partial) * Mth.DEG_TO_RAD;
        Matrix4f sun = new Matrix4f(event.getModelViewMatrix()).rotateY(-Mth.HALF_PI).rotateX(sunAngle).translate(0.0f, 99.5f, 0.0f);
        float t = Math.floorMod(level.getOverworldClockTime(), 24000L) + partial;
        float s = moonOffset(t);
        // nur der Teil des Monds, der vor dem hellen Kern der Sonne steht (beide Quadrate, gleich ausgerichtet)
        float x0 = Math.max(-CORE, s - MOON);
        float x1 = Math.min(CORE, s + MOON);
        float total = Mth.clamp((coverage - 0.96f) / 0.04f, 0.0f, 1.0f);
        float time = (level.getGameTime() + partial) / 20.0f;
        RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Eclipse", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            // die Korona hinter dem Mond: ein bleicher Schein, ein hellerer Ring, feine Strahlen
            if (total > 0.0f) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(ConstellationSky.GLOW));
                RenderSystem.bindDefaultUniforms(pass);
                float breathe = 0.94f + 0.06f * Mth.sin(time * 0.8f);
                draw(pass, glow, new Matrix4f(sun).scale(CORONA, 1.0f, CORONA), new Vector4f(0.78f, 0.84f, 1.0f, 0.42f * total * clear * breathe));
                draw(pass, glow, new Matrix4f(sun).scale(CORE * 1.9f, 1.0f, CORE * 1.9f), new Vector4f(1.0f, 0.97f, 0.9f, 0.75f * total * clear));
                draw(pass, rays, new Matrix4f(sun).rotateY(time * 0.02f), new Vector4f(0.9f, 0.93f, 1.0f, 0.36f * total * clear * breathe));
            }
            // der Mond, wo er die Sonne verdeckt
            if (x1 > x0) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(SHADE));
                RenderSystem.bindDefaultUniforms(pass);
                draw(pass, quad, new Matrix4f(sun).translate(x0, 0.0f, x0).scale(x1 - x0, 1.0f, x1 - x0),
                        new Vector4f(0.015f, 0.015f, 0.03f, clear));
            }
            // der Diamantring: kurz bevor sie ganz verschwindet (und kurz nachdem sie wiederkommt) funkelt die letzte Ecke
            float ring = Mth.sin(Mth.PI * Mth.clamp((coverage - 0.86f) / 0.14f, 0.0f, 1.0f));
            if (coverage < 1.0f && ring > 0.01f) {
                float corner = s < 0.0f ? CORE : -CORE;
                pass.setPipeline(RenderSystem.getCompiledPipeline(ConstellationSky.GLOW));
                RenderSystem.bindDefaultUniforms(pass);
                Matrix4f at = new Matrix4f(sun).translate(corner * 0.85f, -0.2f, corner * 0.85f);
                draw(pass, glow, new Matrix4f(at).scale(9.0f, 1.0f, 9.0f), new Vector4f(1.0f, 0.95f, 0.8f, 0.6f * ring * clear));
                draw(pass, sparkle, new Matrix4f(at).scale(16.0f, 1.0f, 16.0f).rotateY(Mth.PI / 4.0f),
                        new Vector4f(1.0f, 1.0f, 0.95f, ring * clear));
            }
        }
    }

    private static void draw(RenderPass pass, @Nullable Shape shape, Matrix4f pose, Vector4f color) {
        if (shape == null || shape.vertices() == 0 || color.w <= 0.005f) {
            return;
        }
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(pose, color);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setVertexBuffer(0, shape.buffer().slice());
        pass.draw(shape.vertices(), 1, 0, 0);
    }

    // =====================================================================================
    // Die Formen (einmal, in der Ebene y = 0)
    // =====================================================================================

    private interface Filler {
        void fill(BufferBuilder builder);
    }

    private static void build() {
        // ein Quadrat von 0 bis 1 (der Mond, verschoben und gestreckt)
        quad = shape("quad", 6, builder -> {
            int white = ARGB.white(1.0f);
            builder.addVertex(0.0f, 0.0f, 0.0f).setColor(white);
            builder.addVertex(1.0f, 0.0f, 0.0f).setColor(white);
            builder.addVertex(1.0f, 0.0f, 1.0f).setColor(white);
            builder.addVertex(0.0f, 0.0f, 0.0f).setColor(white);
            builder.addVertex(1.0f, 0.0f, 1.0f).setColor(white);
            builder.addVertex(0.0f, 0.0f, 1.0f).setColor(white);
        });
        // ein weicher Schein (Radius 1): innen voll, außen nichts
        glow = shape("glow", 24 * 3, builder -> {
            for (int k = 0; k < 24; k++) {
                float a = k * Mth.TWO_PI / 24.0f;
                float b = (k + 1) * Mth.TWO_PI / 24.0f;
                builder.addVertex(0.0f, 0.0f, 0.0f).setColor(ARGB.white(1.0f));
                builder.addVertex(Mth.sin(a), 0.0f, Mth.cos(a)).setColor(ARGB.white(0.0f));
                builder.addVertex(Mth.sin(b), 0.0f, Mth.cos(b)).setColor(ARGB.white(0.0f));
            }
        });
        // die Strahlen der Korona: unregelmäßig lang, nach außen verblassend
        float[] lengths = {34.0f, 22.0f, 28.0f, 18.0f, 38.0f, 21.0f, 26.0f, 17.0f, 31.0f, 20.0f, 25.0f, 19.0f, 36.0f, 23.0f};
        rays = shape("rays", lengths.length * 3, builder -> {
            for (int k = 0; k < lengths.length; k++) {
                float a = k * Mth.TWO_PI / lengths.length + (k % 2) * 0.11f;
                float base = CORE * 1.05f;
                float side = 0.09f;
                builder.addVertex(Mth.sin(a - side) * base, 0.0f, Mth.cos(a - side) * base).setColor(ARGB.white(0.9f));
                builder.addVertex(Mth.sin(a + side) * base, 0.0f, Mth.cos(a + side) * base).setColor(ARGB.white(0.9f));
                builder.addVertex(Mth.sin(a) * lengths[k], 0.0f, Mth.cos(a) * lengths[k]).setColor(ARGB.white(0.0f));
            }
        });
        // ein Funkeln: vier lange, vier kurze Zacken
        sparkle = shape("sparkle", 8 * 3, builder -> {
            for (int k = 0; k < 8; k++) {
                float a = k * Mth.TWO_PI / 8.0f;
                float b = (k + 1) * Mth.TWO_PI / 8.0f;
                float ra = k % 2 == 0 ? 1.0f : 0.22f;
                float rb = k % 2 == 0 ? 0.22f : 1.0f;
                builder.addVertex(0.0f, 0.0f, 0.0f).setColor(ARGB.white(1.0f));
                builder.addVertex(Mth.sin(a) * ra, 0.0f, Mth.cos(a) * ra).setColor(ARGB.white(0.0f));
                builder.addVertex(Mth.sin(b) * rb, 0.0f, Mth.cos(b) * rb).setColor(ARGB.white(0.0f));
            }
        });
    }

    private static Shape shape(String name, int vertices, Filler filler) {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            filler.fill(builder);
            try (MeshData mesh = builder.buildOrThrow()) {
                return new Shape(RenderSystem.getDevice().createBuffer(() -> "Eclipse " + name, 32, mesh.vertexBuffer()), mesh.drawState().vertexCount());
            }
        }
    }
}
