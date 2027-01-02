package io.github.sirschrolli.kingdomsatwar.client.renderer.games;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.games.ArenaPropEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Zeichnet, was sich in der Großen Arena bewegt (seit 2.0): die Flügel der beiden Gittertore und den Gong, der nach jedem Schlag ausschwingt. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class ArenaPropRenderer extends EntityRenderer<ArenaPropEntity, ArenaPropRenderer.State> {
    /** So weit (Grad) schwingen die Flügel auf. */
    private static final float WIDE = 96.0f;

    public static class State extends EntityRenderState {
        public ItemStackRenderState part = new ItemStackRenderState();
        public ArenaPropEntity.Piece piece = ArenaPropEntity.Piece.GONG;
        public float yaw;
        public float swing;
        public float rung;
    }

    private final ItemModelResolver items;

    public ArenaPropRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ArenaGames.PROP.get(), ArenaPropRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(ArenaPropEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(3.2, 2.5, 3.2).expandTowards(0.0, 2.5, 0.0);
    }

    @Override
    public void extractRenderState(ArenaPropEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.piece = entity.piece();
        state.part = FairParts.part(this.items, state.piece.model, entity.level());
        state.yaw = entity.getYRot();
        float open = entity.swing(partialTicks);
        state.swing = open * open * (3.0f - 2.0f * open);
        state.rung = entity.sinceRung(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw));
        if (state.piece == ArenaPropEntity.Piece.GONG) {
            // der ganze Rahmen zittert ein wenig, wenn er getroffen wird
            float shake = state.rung >= 0.0f && state.rung < 50.0f ? Mth.sin(state.rung * 1.1f) * 3.0f * (1.0f - state.rung / 50.0f) : 0.0f;
            stack.rotate(Axis.XP.rotationDegrees(shake));
            this.part(state, stack, collector);
        } else {
            for (int side = -1; side <= 1; side += 2) {
                stack.pushPose();
                stack.translate(side * state.piece.half, 0.0f, 0.0f);
                // ein Flügel ist der andere, umgedreht; beide schwingen in den Gang hinein
                stack.rotate(Axis.YP.rotationDegrees((side > 0 ? 180.0f : 0.0f) - side * state.swing * WIDE));
                this.part(state, stack, collector);
                stack.popPose();
            }
        }
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }

    private void part(State state, PoseStack stack, SubmitNodeCollector collector) {
        float s = state.piece.scale;
        stack.pushPose();
        stack.scale(s, s, s);
        stack.translate(0.0f, 0.5f, 0.0f);
        state.part.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
    }
}
