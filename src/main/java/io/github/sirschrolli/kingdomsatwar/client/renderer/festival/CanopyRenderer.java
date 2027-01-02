package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ColorGlow;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CanopyEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CrownFlightEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/** Zeichnet den Himmel über dem König (seit 2.0): das Dach aus Samt an vier Stangen, immer genau über ihm; es schwankt ein wenig, wenn die Träger gehen. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class CanopyRenderer extends EntityRenderer<CanopyEntity, CanopyRenderer.State> {
    /** So hoch über dem Boden hängt der Saum, so groß ist das Dach, und so lang sind die Stangen. */
    private static final float EDGE = 2.30f;
    private static final float ROOF = 0.94f;
    private static final float POLE = 1.33f;

    public static class State extends EntityRenderState {
        public ItemStackRenderState roof = new ItemStackRenderState();
        public ItemStackRenderState pole = new ItemStackRenderState();
        public Vec3 shift = Vec3.ZERO;
        public float yaw;
        public float lift;
        public float sway;
        public float time;
    }

    private final ItemModelResolver items;

    public CanopyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.0f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Crowning.CANOPY.get(), CanopyRenderer::new);
        event.registerEntityRenderer(Crowning.CROWN_FLIGHT.get(), Flight::new);
        event.registerEntityRenderer(Crowning.FEAST.get(), FestivalRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected boolean affectedByCulling(CanopyEntity canopy) {
        return false;
    }

    @Override
    public void extractRenderState(CanopyEntity canopy, State state, float partialTicks) {
        super.extractRenderState(canopy, state, partialTicks);
        state.roof = FairParts.part(this.items, "canopy", canopy.level());
        state.pole = FairParts.part(this.items, "canopy_pole", canopy.level());
        state.shift = canopy.place(partialTicks).subtract(state.x, state.y, state.z);
        state.yaw = canopy.heading(partialTicks);
        state.lift = canopy.lift();
        state.time = canopy.tickCount + partialTicks;
        net.minecraft.world.entity.Entity king = canopy.king();
        state.sway = king == null ? 0.0f : (float) Math.min(1.0, Math.hypot(king.getX() - king.xo, king.getZ() - king.zo) * 7.0);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        stack.translate(state.shift.x, state.shift.y, state.shift.z);
        float bob = Mth.sin(state.time * 0.48f) * 0.02f * state.sway;
        stack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        for (int i = 0; i < CanopyEntity.BEARERS; i++) {
            Vec3 at = CanopyEntity.pole(Vec3.ZERO, 0.0f, i);
            stack.pushPose();
            stack.translate(at.x, 0.10f + state.lift + bob, at.z);
            stack.scale(1.0f, POLE, 1.0f);
            stack.translate(0.0f, 0.5f, 0.0f);
            state.pole.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            stack.popPose();
        }
        stack.translate(0.0f, EDGE + state.lift + bob, 0.0f);
        stack.rotate(Axis.ZP.rotationDegrees(Mth.sin(state.time * 0.24f) * (0.25f + 0.55f * state.sway)));
        stack.rotate(Axis.XP.rotationDegrees(Mth.sin(state.time * 0.31f + 1.0f) * (0.25f + 0.45f * state.sway)));
        stack.scale(ROOF, ROOF, ROOF);
        stack.translate(0.0f, 0.5f, 0.0f);
        state.roof.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }

    /** Die Krone auf ihrem Weg vom Kissen zum Haupt: Sie dreht sich langsam, und ein warmes Licht ist um sie. */
    public static class Flight extends EntityRenderer<CrownFlightEntity, Flight.State> {
        public static class State extends EntityRenderState {
            public ItemStackRenderState crown = new ItemStackRenderState();
            public Vec3 shift = Vec3.ZERO;
            public float done;
            public float time;
            public float yaw;
        }

        private final ItemModelResolver items;

        public Flight(EntityRendererProvider.Context context) {
            super(context);
            this.items = context.getItemModelResolver();
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        protected boolean affectedByCulling(CrownFlightEntity crown) {
            return false;
        }

        @Override
        public void extractRenderState(CrownFlightEntity crown, State state, float partialTicks) {
            super.extractRenderState(crown, state, partialTicks);
            state.crown = FairParts.part(this.items, "crown", crown.level());
            state.shift = crown.place(partialTicks - 1.0f).subtract(state.x, state.y, state.z);
            state.done = crown.done(partialTicks - 1.0f);
            state.time = crown.tickCount + partialTicks;
            state.yaw = crown.king() == null ? 0.0f : crown.king().getYHeadRot();
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        }

        @Override
        public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
            stack.pushPose();
            stack.translate(state.shift.x, state.shift.y, state.shift.z);
            Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation);
            Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation);
            float shine = Mth.clamp(state.done * 6.0f, 0.0f, 1.0f);
            float beat = 0.85f + 0.15f * Mth.sin(state.time * 0.35f);
            collector.submitCustomGeometry(stack, ColorGlow.GLOW, (pose, buffer) -> {
                Vector3f center = new Vector3f(0.0f, 0.16f, 0.0f);
                ColorGlow.halo(pose.pose(), buffer, center, right, up, 1.35f * beat, ARGB.color(Math.round(88 * shine), 0xFFB648), 20);
                ColorGlow.halo(pose.pose(), buffer, center, right, up, 0.62f, ARGB.color(Math.round(120 * shine), 0xFFE9A8), 18);
            });
            // (am Ziel schaut ihre Vorderseite dorthin, wohin der König schaut)
            float turn = (1.0f - state.done) * (1.0f - state.done) * 420.0f;
            stack.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw + turn));
            stack.scale(RoyalCrownLayer.WIDE * 0.94f, RoyalCrownLayer.HIGH * 0.94f, RoyalCrownLayer.WIDE * 0.94f);
            stack.translate(0.0f, 0.5f, 0.0f);
            state.crown.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            stack.popPose();
            super.submit(state, stack, collector, camera);
        }
    }
}
