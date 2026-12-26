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
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.BloodMoonPayload;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Camera;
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
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Der Himmel unter dem Blutmond (seit 2.4.0): Über den Himmel legt sich ein dunkles Rot, um den Mond ein roter Hof, und der Mond
 * selbst färbt sich blutrot (er wird mit Rot multipliziert – seine Krater bleiben zu sehen); der Dunst am Horizont färbt sich
 * mit. In der Abenddämmerung zieht das Rot langsam auf, in der Morgendämmerung verblasst es wieder. Ob der Blutmond scheint,
 * sagt der Server ({@link BloodMoonPayload}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BloodMoonSky {
    /** Halbe Größe des Monds bei Abstand 100 (das Bild ist 20 groß, der Mond darin ein Viertel): genau so groß färbt ihn das Rot. */
    private static final float MOON_SIZE = 5.0f;
    private static final float MOON_HALO = 34.0f;
    /** So rot wird der Mond (sein Licht wird damit multipliziert). */
    private static final float TINT_GREEN = 0.16f;
    private static final float TINT_BLUE = 0.12f;

    /** Färbt, was schon da ist: das Bild mal der Farbe (der Mond bleibt hell, wo er hell ist, nur eben rot). */
    static final RenderPipeline TINT = RenderPipelines.SUNRISE_SUNSET.toBuilder()
            .withLocation(KingdomsAtWar.id("pipeline/blood_moon_tint"))
            .withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.DST_COLOR, BlendFactor.ZERO, BlendFactor.ZERO, BlendFactor.ONE)))
            .build();

    private static boolean active;
    private static @Nullable GpuBuffer disc;
    private static @Nullable GpuBuffer halo;
    private static @Nullable GpuBuffer dome;

    private BloodMoonSky() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(BloodMoonPayload.TYPE, (payload, context) -> active = payload.active());
    }

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(TINT);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        active = false;
    }

    /** Scheint der Blutmond (für die Vorführung auch von Hand)? */
    public static boolean active() {
        return active;
    }

    public static void setActive(boolean on) {
        active = on;
    }

    /** Wie rot der Himmel gerade ist (0 bis 1): in der Dämmerung auf- und abschwellend. */
    static float strength(ClientLevel level) {
        if (!active || level.dimension() != Level.OVERWORLD) {
            return 0.0f;
        }
        long t = Math.floorMod(level.getOverworldClockTime(), 24000L);
        if (t < BloodMoon.RISE - 600L || t >= BloodMoon.SET + 600L) {
            return 0.0f;
        }
        float in = Mth.clamp((t - (BloodMoon.RISE - 600L)) / 1200.0f, 0.0f, 1.0f);
        float out = Mth.clamp(((BloodMoon.SET + 600L) - t) / 1200.0f, 0.0f, 1.0f);
        return Math.min(in, out) * (1.0f - level.getRainLevel(1.0f) * 0.5f);
    }

    @SubscribeEvent
    static void afterSky(RenderLevelStageEvent.AfterSky event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        float strength = strength(level);
        if (strength <= 0.01f) {
            return;
        }
        if (disc == null) {
            disc = fan("Blood moon disc", 1.0f, 1.0f, 0.0f, 4);
            halo = fan("Blood moon halo", 1.0f, 0.0f, 0.0f, 32);
            dome = fan("Blood moon sky", 1.0f, 0.55f, 16.0f, 32);
        }
        Camera camera = minecraft.gameRenderer.mainCamera();
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float moonAngle = camera.attributeProbe().getValue(EnvironmentAttributes.MOON_ANGLE, partial) * Mth.DEG_TO_RAD;
        Matrix4f view = new Matrix4f(event.getModelViewMatrix());
        Matrix4f moon = new Matrix4f(view).rotateY(-90.0f * Mth.DEG_TO_RAD).rotateX(moonAngle).translate(0.0f, 100.0f, 0.0f);
        float pulse = 0.92f + 0.08f * Mth.sin((level.getGameTime() + partial) * 0.05f);
        RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Blood moon sky", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(),
                        OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.SUNRISE_SUNSET));
            RenderSystem.bindDefaultUniforms(pass);
            // der ganze Himmel in dunklem Rot
            draw(pass, dome, 34, new Matrix4f(view).scale(512.0f, 1.0f, 512.0f), new Vector4f(0.46f, 0.02f, 0.03f, 0.30f * strength));
            // der Hof um den Mond
            draw(pass, halo, 34, new Matrix4f(moon).scale(MOON_HALO, 1.0f, MOON_HALO), new Vector4f(0.95f, 0.10f, 0.06f, 0.42f * strength * pulse));
            // und der Mond selbst, blutrot
            pass.setPipeline(RenderSystem.getCompiledPipeline(TINT));
            RenderSystem.bindDefaultUniforms(pass);
            draw(pass, disc, 6, new Matrix4f(moon).scale(MOON_SIZE, 1.0f, MOON_SIZE),
                    new Vector4f(1.0f, Mth.lerp(strength, 1.0f, TINT_GREEN), Mth.lerp(strength, 1.0f, TINT_BLUE), 1.0f));
        }
    }

    private static void draw(RenderPass pass, GpuBuffer buffer, int vertices, Matrix4f pose, Vector4f color) {
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(pose, color);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setVertexBuffer(0, buffer.slice());
        pass.draw(vertices, 1, 0, 0);
    }

    /**
     * Eine Scheibe aus {@code sides} Dreiecken um die Mitte in der Ebene y = {@code height} – mit 32 ein Kreis (Radius 1), mit 4
     * ein Quadrat (von −1 bis 1, wie der Mond): innen {@code inner}, am Rand {@code outer} deckend, so wird sie eine volle Scheibe
     * oder ein nach außen verblassender Hof. Ihre Vorderseite zeigt nach unten, zum Betrachter (die Rückseite wird nicht
     * gezeichnet).
     */
    private static GpuBuffer fan(String name, float inner, float outer, float height, int sides) {
        int vertices = sides + 2;
        float offset = sides == 4 ? Mth.PI / 4.0f : 0.0f;
        float radius = sides == 4 ? Mth.SQRT_OF_TWO : 1.0f;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            builder.addVertex(0.0f, height, 0.0f).setColor(ARGB.white(inner));
            for (int i = 0; i <= sides; i++) {
                float angle = offset - i * Mth.TWO_PI / sides;
                builder.addVertex(Mth.sin(angle) * radius, height, Mth.cos(angle) * radius).setColor(ARGB.white(outer));
            }
            try (MeshData mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> name, 32, mesh.vertexBuffer());
            }
        }
    }

    /** Der Dunst färbt sich mit: zum dunklen Rot hin. */
    @SubscribeEvent
    static void onFogColor(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float strength = strength(level) * 0.55f;
        if (strength <= 0.0f) {
            return;
        }
        event.setRed(Mth.lerp(strength, event.getRed(), 0.34f));
        event.setGreen(Mth.lerp(strength, event.getGreen(), 0.03f));
        event.setBlue(Mth.lerp(strength, event.getBlue(), 0.04f));
    }
}
