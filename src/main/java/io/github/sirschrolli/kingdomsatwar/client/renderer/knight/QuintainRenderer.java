package io.github.sirschrolli.kingdomsatwar.client.renderer.knight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Die Stechpuppe (seit 2.5.2): ihr Modell, der Balken im Winkel, den der Server vorgibt (siehe {@link QuintainEntity}). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class QuintainRenderer extends EntityRenderer<QuintainEntity, QuintainRenderer.State> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/quintain/quintain.png");

    public static class State extends EntityRenderState {
        public float yRot;
        public float spin;
        public float spinSpeed;
        public float sinceStrike = 100.0f;
    }

    /** Nur für Vorführungen: fester Winkel des Balkens (Grad) und feste Drehgeschwindigkeit je Puppe. */
    public static final java.util.Map<java.util.UUID, float[]> DEV_POSE = new java.util.concurrent.ConcurrentHashMap<>();

    private final QuintainModel model;

    public QuintainRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new QuintainModel(context.bakeLayer(QuintainModel.LAYER));
        this.shadowRadius = 0.6f;
    }

    @SubscribeEvent
    static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(QuintainModel.LAYER, QuintainModel::createLayer);
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Knights.QUINTAIN_ENTITY.get(), QuintainRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(QuintainEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        float[] pose = DEV_POSE.isEmpty() ? null : DEV_POSE.get(entity.getUUID());
        if (pose != null) {
            state.spin = pose[0];
            state.spinSpeed = pose[1];
            state.sinceStrike = pose.length > 2 ? pose[2] : 100.0f;
            return;
        }
        state.spin = entity.spin(partialTicks);
        state.spinSpeed = entity.spinSpeed();
        state.sinceStrike = entity.sinceStrike(partialTicks);
    }

    @Override
    protected AABB getBoundingBoxForCulling(QuintainEntity entity, float partialTicks) {
        // der Balken mit Schild und Sandsack reicht über die Füße hinaus
        return entity.getBoundingBox().inflate(0.6, 0.2, 0.6);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(180.0f - state.yRot));
        poseStack.scale(-1.0f, -1.0f, 1.0f);
        poseStack.translate(0.0f, -1.501f, 0.0f);
        collector.submitModel(this.model, state, poseStack, this.model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY,
                -1, null, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
