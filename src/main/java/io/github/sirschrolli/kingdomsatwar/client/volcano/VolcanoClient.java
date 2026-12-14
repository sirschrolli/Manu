package io.github.sirschrolli.kingdomsatwar.client.volcano;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.VolcanoShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Volcanic;
import io.github.sirschrolli.kingdomsatwar.volcano.LavaBombEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * Der Vulkanausbruch im Spiel (seit 3.7.1): Die Erde bebt (die Kamera wackelt sacht, solange der Server ein Beben meldet, und klingt dann
 * ab), und die Lavabomben fliegen als glühende, sich überschlagende Brocken Vulkangestein (ihre Feuerfahne streuen sie selbst).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class VolcanoClient {
    /** Wie stark die Erde gerade bebt (0 bis 1, klingt ab). */
    private static float quake;
    private static float oldQuake;

    private VolcanoClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(VolcanoShakePayload.TYPE, (payload, context) -> quake = Math.max(quake, Mth.clamp(payload.strength(), 0.0f, 1.0f)));
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Volcanic.LAVA_BOMB.get(), LavaBombRenderer::new);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        oldQuake = quake;
        quake *= 0.94f;
        if (quake < 0.01f) {
            quake = 0.0f;
        }
    }

    /** Das Beben: die Kamera zittert ein wenig (höchstens gut ein Grad), unregelmäßig. */
    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float strength = Mth.lerp(event.getPartialTick(), oldQuake, quake);
        if (strength <= 0.0f || Minecraft.getInstance().level == null) {
            return;
        }
        float time = (Minecraft.getInstance().level.getGameTime() + event.getPartialTick()) * 1.7f;
        float amount = 1.2f * strength;
        event.setPitch(event.getPitch() + amount * (Mth.sin(time * 2.3f) * 0.6f + Mth.sin(time * 5.1f) * 0.4f));
        event.setYaw(event.getYaw() + amount * 0.7f * (Mth.sin(time * 1.9f + 1.3f) * 0.6f + Mth.sin(time * 4.3f) * 0.4f));
        event.setRoll(event.getRoll() + amount * 0.5f * Mth.sin(time * 3.7f + 0.4f));
    }

    /** Die Lavabombe: ein Brocken glühendes Vulkangestein, der sich im Flug überschlägt – leuchtend, er braucht kein Licht. */
    static class LavaBombRenderer extends EntityRenderer<LavaBombEntity, LavaBombRenderer.State> {
        private static final int FULL_BRIGHT = 0xF000F0;
        private static final float SIZE = 0.85f;

        public static class State extends EntityRenderState {
            public final BlockModelRenderState block = new BlockModelRenderState();
            public float spin;
        }

        private final BlockModelResolver blockModelResolver;

        LavaBombRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.blockModelResolver = context.getBlockModelResolver();
            this.shadowRadius = 0.3f;
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(LavaBombEntity entity, State state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            this.blockModelResolver.update(state.block, ModBlocks.GLOWING_VOLCANIC_ROCK.get().defaultBlockState(),
                    EndermanRenderer.BLOCK_DISPLAY_CONTEXT);
            state.spin = entity.spin(partialTicks);
            state.lightCoords = FULL_BRIGHT;
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            if (!state.block.isEmpty()) {
                poseStack.pushPose();
                poseStack.translate(0.0f, SIZE * 0.5f, 0.0f);
                poseStack.rotate(Axis.YP.rotationDegrees(state.spin * 0.6f));
                poseStack.rotate(Axis.XP.rotationDegrees(state.spin));
                poseStack.scale(SIZE, SIZE, SIZE);
                poseStack.translate(-0.5f, -0.5f, -0.5f);
                state.block.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }
}
