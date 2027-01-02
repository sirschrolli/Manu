package io.github.sirschrolli.kingdomsatwar.client.renderer.magpie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RogueRenderer;
import io.github.sirschrolli.kingdomsatwar.magpie.DenPropEntity;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Die Möbel im Nest der Elstern (seit 2.0): vorn ist −z, 1 ist ein Block. Hier melden sich auch die anderen Zeichner der Diebesgilde an. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class DenPropRenderer extends EntityRenderer<DenPropEntity, DenPropRenderer.State> {
    public static class State extends EntityRenderState {
        public ItemStackRenderState part = new ItemStackRenderState();
        public float yaw;
        public float scale = 1.0f;
    }

    private final ItemModelResolver items;

    public DenPropRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MagpieGuild.PROP.get(), DenPropRenderer::new);
        event.registerEntityRenderer(MagpieGuild.THIEF.get(), RogueRenderer::new);
        event.registerEntityRenderer(MagpieGuild.MAGPIE.get(), RogueRenderer::new);
        event.registerEntityRenderer(MagpieGuild.FLOCK.get(), FlockRenderer::new);
        event.registerEntityRenderer(MagpieGuild.FEATHER_FLIGHT.get(), FeatherFlightRenderer::new);
        event.registerEntityRenderer(MagpieGuild.THROWN_SMOKE_BALL.get(), SmokeBallRenderer::new);
        event.registerBlockEntityRenderer(MagpieGuild.TRINKET_ENTITY.get(), TrinketRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(DenPropEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.7, 1.6, 1.7);
    }

    @Override
    public void extractRenderState(DenPropEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        DenPropEntity.Piece piece = entity.piece();
        state.part = FairParts.part(this.items, piece.model, entity.level());
        state.yaw = entity.getYRot();
        state.scale = piece.scale;
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw));
        stack.scale(state.scale, state.scale, state.scale);
        stack.translate(0.0f, 0.5f, 0.0f);
        state.part.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }
}
