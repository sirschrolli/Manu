package io.github.sirschrolli.kingdomsatwar.client.renderer.sky;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Licht ganz zuletzt (seit 2.0). Die Wolken zeichnet das Spiel nach allen Wesen; weil Licht keine Tiefe schreibt, legten sie sich als graue Flecken über alles, was hoch am Himmel leuchtet
 * (aufgefallen am Drachen des Feuerwerks). Was hier angemeldet wird, kommt erst ins Bild, wenn die Welt samt Wolken fertig ist – Berge und Häuser verdecken es trotzdem.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class LateGlow {
    /** Zeichnet Vierecke im Format der Wesen (Ort, Farbe, Textur, Überzug, Licht, Normale). */
    @FunctionalInterface
    public interface Painter {
        void paint(PoseStack.Pose pose, VertexConsumer buffer);
    }

    private record Job(Identifier texture, PoseStack.Pose pose, Painter painter) {}

    /** So viele Bilder lang bleibt ein Puffer liegen, ehe er freigegeben wird (die Grafikkarte liest ihn vielleicht noch). */
    private static final int KEEP = 4;
    private static final int MOST = 64;
    private static final List<Job> JOBS = new ArrayList<>();
    private static final ArrayDeque<GpuBuffer> USED = new ArrayDeque<>();
    private static @Nullable ByteBufferBuilder memory;
    private static int idle;

    private LateGlow() {}

    /** Meldet etwas für dieses Bild an; {@code poseStack} steht wie beim Zeichnen eines Wesens. */
    public static void submit(Identifier texture, PoseStack poseStack, Painter painter) {
        if (JOBS.size() < MOST) {
            JOBS.add(new Job(texture, poseStack.last().copy(), painter));
        }
    }

    @SubscribeEvent
    static void afterLevel(RenderLevelStageEvent.AfterLevel event) {
        if (JOBS.isEmpty()) {
            if (memory != null && ++idle > 200) {
                memory.close();
                memory = null;
                while (!USED.isEmpty()) {
                    USED.removeFirst().close();
                }
            }
            return;
        }
        idle = 0;
        ByteBufferBuilder bytes = memory == null ? memory = new ByteBufferBuilder(1 << 19) : memory;
        Matrix4f view = new Matrix4f(event.getModelViewMatrix());
        int i = 0;
        while (i < JOBS.size()) {
            Identifier texture = JOBS.get(i).texture();
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, GlowRenderTypes.glow(texture).format());
            for (; i < JOBS.size() && JOBS.get(i).texture().equals(texture); i++) {
                JOBS.get(i).painter().paint(JOBS.get(i).pose(), builder);
            }
            try (MeshData mesh = builder.build()) {
                if (mesh != null) {
                    draw(mesh, texture, view);
                }
            }
        }
        JOBS.clear();
    }

    private static void draw(MeshData mesh, Identifier texture, Matrix4f view) {
        int count = mesh.drawState().indexCount();
        GpuBuffer vertices = RenderSystem.getDevice().createBuffer(() -> "Late glow", 32, mesh.vertexBuffer());
        USED.addLast(vertices);
        while (USED.size() > KEEP) {
            USED.removeFirst().close();
        }
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer indexBuffer = indices.getBuffer(count);
        Minecraft minecraft = Minecraft.getInstance();
        AbstractTexture image = minecraft.getTextureManager().getTexture(texture);
        RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1.0f, 1.0f, 1.0f, 1.0f));
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Late glow", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(GlowRenderTypes.GLOW));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("Sampler0", image.getTextureView(), image.getSampler());
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(count, 1, 0, 0, 0);
        }
    }
}
