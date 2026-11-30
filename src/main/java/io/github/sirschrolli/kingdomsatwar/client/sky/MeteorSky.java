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
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.MeteorShowerPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Sternschnuppen am Himmel (seit 2.4.2): In Sternschnuppennächten ({@link MeteorShowerPayload}) zieht alle ein, zwei Sekunden
 * eine helle Leuchtspur über den Himmel – mit hellem Kopf und verblassendem Schweif, aufleuchtend und wieder verlöschend.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class MeteorSky {
    /** Leuchtet auf, was dahinter ist (wie ein Blitz) – von beiden Seiten. */
    static final RenderPipeline STREAK = RenderPipelines.SUNRISE_SUNSET.toBuilder()
            .withLocation(KingdomsAtWar.id("pipeline/meteor_streak"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withCull(false)
            .build();
    /** Im Schnitt alle so vielen Ticks eine neue Sternschnuppe. */
    private static final int EVERY = 26;

    /** Eine Sternschnuppe: wo am Himmel (Richtung, Höhe), wohin sie zieht, wie lang, wie breit, wann und wie lange. */
    private record Streak(float azimuth, float altitude, float heading, float length, float width, float travel, long born, int life) {}

    private static final List<Streak> STREAKS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static boolean active;
    /** Für die Vorführung: so viel öfter fallen sie (1: wie im Spiel). */
    public static float boost = 1.0f;
    private static @Nullable GpuBuffer streak;

    private MeteorSky() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(MeteorShowerPayload.TYPE, (payload, context) -> active = payload.active());
    }

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(STREAK);
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        active = false;
        STREAKS.clear();
    }

    public static boolean active() {
        return active;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            STREAKS.clear();
            return;
        }
        long now = level.getGameTime();
        STREAKS.removeIf(s -> now - s.born() > s.life());
        if (active && level.dimension() == Level.OVERWORLD && RANDOM.nextFloat() < boost / EVERY && STREAKS.size() < 24) {
            STREAKS.add(new Streak(RANDOM.nextFloat() * Mth.TWO_PI, (18.0f + RANDOM.nextFloat() * 55.0f) * Mth.DEG_TO_RAD,
                    RANDOM.nextFloat() * Mth.TWO_PI, 12.0f + RANDOM.nextFloat() * 12.0f, 0.5f + RANDOM.nextFloat() * 0.35f,
                    18.0f + RANDOM.nextFloat() * 18.0f, now, 14 + RANDOM.nextInt(12)));
        }
    }

    @SubscribeEvent
    static void afterSky(RenderLevelStageEvent.AfterSky event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || STREAKS.isEmpty() || level.dimension() != Level.OVERWORLD) {
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float stars = Math.min(1.0f, minecraft.gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.STAR_BRIGHTNESS, partial)
                * 2.5f) * (1.0f - level.getRainLevel(partial));
        if (stars <= 0.02f) {
            return;
        }
        if (streak == null) {
            streak = streak();
        }
        Matrix4f view = new Matrix4f(event.getModelViewMatrix());
        float now = level.getGameTime() + partial;
        RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Meteor streaks", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(),
                        OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(STREAK));
            RenderSystem.bindDefaultUniforms(pass);
            for (Streak s : STREAKS) {
                float progress = Mth.clamp((now - s.born()) / s.life(), 0.0f, 1.0f);
                float glow = Mth.sin(progress * Mth.PI) * stars;
                if (glow <= 0.01f) {
                    continue;
                }
                Matrix4f at = new Matrix4f(view).rotateY(s.azimuth()).rotateX(Mth.HALF_PI - s.altitude()).translate(0.0f, 100.0f, 0.0f)
                        .rotateY(s.heading()).translate(s.travel() * progress, 0.0f, 0.0f);
                float length = s.length() * (0.55f + 0.45f * progress);
                // ein weicher Schein, darüber die helle Spur
                draw(pass, new Matrix4f(at).scale(length * 0.8f, 1.0f, s.width() * 3.2f), new Vector4f(0.6f, 0.75f, 1.0f, glow * 0.35f));
                draw(pass, new Matrix4f(at).scale(length, 1.0f, s.width()), new Vector4f(1.0f, 1.0f, 1.0f, glow));
            }
        }
    }

    private static void draw(RenderPass pass, Matrix4f pose, Vector4f color) {
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(pose, color);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setVertexBuffer(0, streak.slice());
        pass.draw(6, 1, 0, 0);
    }

    /** Die Form einer Sternschnuppe: vorn der helle Kopf, nach hinten (bis −1) ein spitz zulaufender, verblassender Schweif. */
    private static GpuBuffer streak() {
        int vertices = 6;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            builder.addVertex(0.0f, 0.0f, 0.0f).setColor(ARGB.white(1.0f));
            builder.addVertex(0.02f, 0.0f, 0.5f).setColor(ARGB.white(0.6f));
            builder.addVertex(-1.0f, 0.0f, 0.0f).setColor(ARGB.white(0.0f));
            builder.addVertex(0.02f, 0.0f, -0.5f).setColor(ARGB.white(0.6f));
            builder.addVertex(0.1f, 0.0f, 0.0f).setColor(ARGB.white(0.3f));
            builder.addVertex(0.02f, 0.0f, 0.5f).setColor(ARGB.white(0.6f));
            try (MeshData mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "Meteor streak", 32, mesh.vertexBuffer());
            }
        }
    }
}
