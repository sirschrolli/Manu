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
import io.github.sirschrolli.kingdomsatwar.registry.Starlore;
import io.github.sirschrolli.kingdomsatwar.sky.Constellation;
import io.github.sirschrolli.kingdomsatwar.sky.Stargazing;
import java.util.EnumMap;
import java.util.Map;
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
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Die Sternbilder am Nachthimmel (seit 3.6.4): ihre Sterne heller und größer als die von Minecraft, mit einem weichen Schein, dazwischen
 * zarte Linien; sie ziehen mit den Sternen über den Himmel. Schaut man eines durch das Fernrohr an, leuchten seine Linien in seiner Farbe
 * auf. Dazu, was das Fernrohr gerade anschaut und wie lange schon (für die Anzeige, {@link StargazeHud}). Seit 3.7.3 stehen nur die
 * Sternbilder dieser Nacht am Himmel (das sagt der Server); kommt eines dazu oder geht, blendet es weich ein oder aus.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ConstellationSky {
    /** Leuchtet auf, was dahinter ist (wie ein Blitz) – von beiden Seiten, aus Dreiecken. */
    static final RenderPipeline GLOW = RenderPipelines.SUNRISE_SUNSET.toBuilder()
            .withLocation(KingdomsAtWar.id("pipeline/constellation"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    private static final float RADIUS = 100.0f;

    private record Shape(GpuBuffer buffer, int vertices) {}

    private static final Map<Constellation, Shape> HALOS = new EnumMap<>(Constellation.class);
    private static final Map<Constellation, Shape> CORES = new EnumMap<>(Constellation.class);
    private static final Map<Constellation, Shape> LINES = new EnumMap<>(Constellation.class);

    /** Was das Fernrohr gerade anschaut, wie lange schon (Takte) und wie hell es aufleuchtet (weich). */
    private static @Nullable Constellation aimed;
    private static int watched;
    private static final Map<Constellation, Float> HIGHLIGHT = new EnumMap<>(Constellation.class);
    /** Welche Sternbilder heute Nacht am Himmel stehen (die Bits, vom Server) und wie sichtbar jedes gerade ist (weich, 0..1). */
    private static int tonight;
    private static final Map<Constellation, Float> PRESENCE = new EnumMap<>(Constellation.class);
    /** Schaut er gerade durchs Fernrohr zum Nachthimmel hinauf (wie lange schon, Takte)? */
    private static int skyward;
    /**
     * Wie viel weiter das Fernrohr nachts am Himmel blickt als sonst (sonst ein Zehntel des Blickfelds – so passt ein ganzes Sternbild
     * mit etwas Himmel drumherum hinein; seit 3.7.3 etwas weiter, die neuen sind höher); weich, damit es nicht springt.
     */
    static final float WIDEN = 4.4f;
    private static float widen = 1.0f;
    private static float oldWiden = 1.0f;

    private ConstellationSky() {}

    @SubscribeEvent
    static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(GLOW);
    }

    // =====================================================================================
    // Was das Fernrohr anschaut
    // =====================================================================================

    /** Das Sternbild im Fernrohr (null: keins). */
    public static @Nullable Constellation aimed() {
        return aimed;
    }

    /** Wie weit es schon angeschaut ist (0..1). */
    public static float progress() {
        return Math.min(1.0f, watched / (float) Stargazing.WATCH_TICKS);
    }

    /** Welche Sternbilder heute Nacht am Himmel stehen (die Bits). */
    public static int tonight() {
        return tonight;
    }

    /** Der Server sagt, welche Sternbilder heute Nacht am Himmel stehen. */
    public static void setTonight(int mask) {
        tonight = mask;
    }

    /** Wie lange er schon durchs Fernrohr zum Nachthimmel hinaufschaut (Takte; 0: gar nicht). */
    public static int skyward() {
        return skyward;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        oldWiden = widen;
        if (level == null || minecraft.player == null) {
            aimed = null;
            watched = 0;
            widen = 1.0f;
            skyward = 0;
            if (level == null) {
                // abgemeldet: Was heute Nacht am Himmel steht, sagt der nächste Server
                tonight = 0;
                PRESENCE.clear();
            }
            return;
        }
        boolean gazing = Stargazing.canWatch(minecraft.player);
        Constellation now = gazing ? Stargazing.aimed(minecraft.player.getViewVector(1.0f),
                Stargazing.starAngle(level, minecraft.player.getEyePosition()), tonight) : null;
        // zum Nachthimmel hinauf (nicht über die Landschaft): das weitere Feld
        boolean up = gazing && minecraft.player.getViewVector(1.0f).y > 0.2 && minecraft.options.getCameraType().isFirstPerson();
        skyward = up ? skyward + 1 : 0;
        float wide = up ? WIDEN : 1.0f;
        widen += (wide - widen) * 0.3f;
        if (Math.abs(widen - wide) < 0.005f) {
            widen = wide;
        }
        if (now != aimed) {
            watched = 0;
        }
        aimed = now;
        if (now != null) {
            watched++;
        }
        for (Constellation c : Constellation.values()) {
            float target = c == aimed ? 1.0f : 0.0f;
            float value = HIGHLIGHT.getOrDefault(c, 0.0f);
            HIGHLIGHT.put(c, value + (target - value) * 0.18f);
            // kommt eines an den Himmel oder geht es, blendet es über zwei Sekunden ein oder aus
            float shown = PRESENCE.getOrDefault(c, -1.0f);
            boolean there = (tonight & c.bit()) != 0;
            if (shown < 0.0f) {
                shown = there ? 1.0f : 0.0f;
            }
            PRESENCE.put(c, Mth.clamp(shown + (there ? 0.025f : -0.025f), 0.0f, 1.0f));
        }
    }

    /** Durchs Fernrohr zum Nachthimmel: ein weiteres Blickfeld (nur das der Welt, nicht das der Hand; nie weiter als ohne Fernrohr). */
    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        float wide = Mth.lerp(event.getPartialTick(), oldWiden, widen);
        if (wide <= 1.001f) {
            return;
        }
        float configured = Minecraft.getInstance().options.fov().get().floatValue();
        if (event.getFOV() < configured * 0.5f) {
            event.setFOV(Math.min(event.getFOV() * wide, configured));
        }
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @SubscribeEvent
    static void afterSky(RenderLevelStageEvent.AfterSky event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || level.dimension() != Level.OVERWORLD || minecraft.player == null) {
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var probe = minecraft.gameRenderer.mainCamera().attributeProbe();
        float stars = Math.min(1.0f, probe.getValue(EnvironmentAttributes.STAR_BRIGHTNESS, partial) * 2.2f) * (1.0f - level.getRainLevel(partial));
        if (stars <= 0.02f) {
            return;
        }
        if (HALOS.isEmpty()) {
            build();
        }
        float angle = probe.getValue(EnvironmentAttributes.STAR_ANGLE, partial) * Mth.DEG_TO_RAD;
        Matrix4f sky = new Matrix4f(event.getModelViewMatrix()).rotateY(-Mth.HALF_PI).rotateX(angle);
        Stargazing.Stargazer gazer = minecraft.player.getData(Starlore.STARGAZER);
        float time = (level.getGameTime() + partial) / 20.0f;
        RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Constellations", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(),
                        OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(GLOW));
            RenderSystem.bindDefaultUniforms(pass);
            for (Constellation c : Constellation.values()) {
                // nur die Sternbilder dieser Nacht (weich ein- und ausgeblendet)
                float shown = PRESENCE.getOrDefault(c, 0.0f);
                if (shown <= 0.01f) {
                    continue;
                }
                float lit = HIGHLIGHT.getOrDefault(c, 0.0f);
                float twinkle = (0.88f + 0.12f * Mth.sin(time * 1.7f + c.ordinal() * 2.1f)) * shown;
                float r = ARGB.redFloat(c.color());
                float g = ARGB.greenFloat(c.color());
                float b = ARGB.blueFloat(c.color());
                // die Linien: zart, bei gefundenen etwas deutlicher, im Fernrohr hell in der Farbe des Sternbilds
                float line = (stars * (gazer.has(c) ? 0.3f : 0.18f) + stars * 0.65f * lit) * shown;
                draw(pass, sky, LINES.get(c), new Vector4f(Mth.lerp(lit, 0.75f, r), Mth.lerp(lit, 0.82f, g), Mth.lerp(lit, 0.95f, b), line));
                // der Schein um jeden Stern, darüber der helle Kern
                draw(pass, sky, HALOS.get(c), new Vector4f(r, g, b, stars * (0.32f + 0.5f * lit) * twinkle));
                draw(pass, sky, CORES.get(c), new Vector4f(1.0f, 1.0f, 1.0f, stars * (0.85f + 0.15f * lit) * twinkle));
            }
        }
    }

    private static void draw(RenderPass pass, Matrix4f pose, @Nullable Shape shape, Vector4f color) {
        if (shape == null || shape.vertices() == 0 || color.w <= 0.005f) {
            return;
        }
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(pose, color);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setVertexBuffer(0, shape.buffer().slice());
        pass.draw(shape.vertices(), 1, 0, 0);
    }

    /** Die Formen aller Sternbilder (einmal, im Raum der Sterne von Minecraft, 100 Blöcke entfernt). */
    private static void build() {
        for (Constellation c : Constellation.values()) {
            int n = c.stars().length;
            Vector3f[] at = new Vector3f[n];
            for (int i = 0; i < n; i++) {
                at[i] = c.star(i).mul(RADIUS);
            }
            // die Größe der Sterne: der erste und jeder dritte etwas heller
            HALOS.put(c, shape("halo " + c.id(), n * 24, builder -> {
                for (int i = 0; i < n; i++) {
                    fan(builder, at[i], (i % 3 == 0 ? 2.6f : 2.0f), 8, 0.0f, 1.0f, 0.0f);
                }
            }));
            CORES.put(c, shape("core " + c.id(), n * 24, builder -> {
                for (int i = 0; i < n; i++) {
                    float size = i % 3 == 0 ? 0.95f : 0.7f;
                    fan(builder, at[i], size, 8, 0.32f, 1.0f, 0.75f);
                }
            }));
            int[][] lines = c.lines();
            LINES.put(c, shape("lines " + c.id(), lines.length * 6, builder -> {
                for (int[] line : lines) {
                    segment(builder, at[line[0]], at[line[1]], 0.13f, 1.6f);
                }
            }));
        }
    }

    private interface Filler {
        void fill(BufferBuilder builder);
    }

    private static Shape shape(String name, int vertices, Filler filler) {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            filler.fill(builder);
            try (MeshData mesh = builder.buildOrThrow()) {
                return new Shape(RenderSystem.getDevice().createBuffer(() -> "Constellation " + name, 32, mesh.vertexBuffer()),
                        mesh.drawState().vertexCount());
            }
        }
    }

    /**
     * Ein Stern aus {@code points} Dreiecken um {@code center}: die Mitte mit {@code middle}, der Rand mit {@code rim} Deckkraft; mit
     * {@code spike} > 0 werden jede zweite Spitze länger (ein funkelnder Stern), sonst ein runder Schein.
     */
    private static void fan(BufferBuilder builder, Vector3f center, float size, int points, float spike, float middle, float rim) {
        Vector3f normal = new Vector3f(center).normalize();
        Vector3f u = new Vector3f(normal).cross(Math.abs(normal.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).normalize();
        Vector3f v = new Vector3f(normal).cross(u).normalize();
        Vector3f[] rimAt = new Vector3f[points];
        for (int k = 0; k < points; k++) {
            float a = k * Mth.TWO_PI / points;
            float reach = spike > 0.0f ? (k % 2 == 0 ? size : size * spike) : size;
            rimAt[k] = new Vector3f(center).add(new Vector3f(u).mul(Mth.cos(a) * reach)).add(new Vector3f(v).mul(Mth.sin(a) * reach));
        }
        for (int k = 0; k < points; k++) {
            Vector3f p = rimAt[k];
            Vector3f q = rimAt[(k + 1) % points];
            builder.addVertex(center.x, center.y, center.z).setColor(ARGB.white(middle));
            builder.addVertex(p.x, p.y, p.z).setColor(ARGB.white(rim));
            builder.addVertex(q.x, q.y, q.z).setColor(ARGB.white(rim));
        }
    }

    /** Eine zarte Linie von {@code a} nach {@code b}, an beiden Enden um {@code inset} gekürzt (damit sie die Sterne nicht berührt). */
    private static void segment(BufferBuilder builder, Vector3f a, Vector3f b, float width, float inset) {
        Vector3f dir = new Vector3f(b).sub(a);
        float length = dir.length();
        if (length <= inset * 2.0f) {
            return;
        }
        dir.normalize();
        Vector3f from = new Vector3f(a).add(new Vector3f(dir).mul(inset));
        Vector3f to = new Vector3f(b).sub(new Vector3f(dir).mul(inset));
        Vector3f normal = new Vector3f(from).add(to).normalize();
        Vector3f side = new Vector3f(dir).cross(normal).normalize().mul(width);
        Vector3f p0 = new Vector3f(from).add(side);
        Vector3f p1 = new Vector3f(from).sub(side);
        Vector3f p2 = new Vector3f(to).sub(side);
        Vector3f p3 = new Vector3f(to).add(side);
        int color = ARGB.white(1.0f);
        builder.addVertex(p0.x, p0.y, p0.z).setColor(color);
        builder.addVertex(p1.x, p1.y, p1.z).setColor(color);
        builder.addVertex(p2.x, p2.y, p2.z).setColor(color);
        builder.addVertex(p0.x, p0.y, p0.z).setColor(color);
        builder.addVertex(p2.x, p2.y, p2.z).setColor(color);
        builder.addVertex(p3.x, p3.y, p3.z).setColor(color);
    }
}
