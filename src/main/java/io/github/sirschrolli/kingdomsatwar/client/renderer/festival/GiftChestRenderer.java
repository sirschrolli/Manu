package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ColorGlow;
import io.github.sirschrolli.kingdomsatwar.embassy.GiftChestEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Embassy;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/**
 * Die Prunktruhe (seit 2.0): der Kasten, der Deckel an seiner Angel und, solange sie getragen wird, zwei Stangen. Ist sie offen, steigt goldener Schein heraus, und darüber dreht sich die Gabe.
 * Das Modell ({@code tools/kueche/gaben.py}) ist 22 Punkte lang; seine lange Seite liegt in der Richtung, in die die Truhe schaut.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public class GiftChestRenderer extends EntityRenderer<GiftChestEntity, GiftChestRenderer.State> {
    private static final float P = GiftChestEntity.SCALE / 16.0f;
    /** Wo der Deckel angeschlagen ist (Punkte über dem Boden, hinter der Mitte), und wie weit er aufgeht. */
    private static final float HINGE_Y = 11.0f;
    private static final float HINGE_Z = 7.0f;
    private static final float WIDE = 108.0f;
    /** So weit neben der Mitte laufen die Stangen (Punkte). */
    private static final float SIDE = 8.4f;
    private static final float POLE_Y = 8.0f;

    public static class State extends EntityRenderState {
        public float yaw;
        public float lid;
        public float openFor;
        public boolean poles;
        /** Die Kiste der Schmuggler (ohne Deckel). */
        public boolean crate;
        /** Wie sehr sie an den Stangen schwingt. */
        public float sway;
        public ItemStackRenderState box;
        public ItemStackRenderState cover;
        public ItemStackRenderState pole;
        public final ItemStackRenderState gift = new ItemStackRenderState();
    }

    private final ItemModelResolver items;

    public GiftChestRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.6f;
    }

    @SubscribeEvent
    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Embassy.GIFT_CHEST.get(), GiftChestRenderer::new);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(GiftChestEntity entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.6, 1.0, 1.6);
    }

    @Override
    public void extractRenderState(GiftChestEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yaw = entity.getYRot(partialTicks);
        state.lid = entity.lid(partialTicks);
        state.openFor = entity.openFor(partialTicks);
        state.poles = entity.poles();
        double speed = entity.position().subtract(entity.xo, entity.yo, entity.zo).horizontalDistance();
        state.sway = state.poles ? (float) Math.min(1.0, speed * 9.0) * Mth.sin((entity.tickCount + partialTicks) * 0.55f) : 0.0f;
        state.crate = entity.crate();
        state.box = FairParts.part(this.items, state.crate ? "smuggle_crate" : "gift_chest", entity.level());
        state.cover = state.crate ? state.box : FairParts.part(this.items, "gift_lid", entity.level());
        state.pole = FairParts.part(this.items, "gift_pole", entity.level());
        this.items.updateForTopItem(state.gift, entity.gift(), ItemDisplayContext.GROUND, entity.level(), null, 0);
    }

    private static void part(State state, ItemStackRenderState part, PoseStack stack, SubmitNodeCollector collector, int light) {
        stack.pushPose();
        stack.scale(GiftChestEntity.SCALE, GiftChestEntity.SCALE, GiftChestEntity.SCALE);
        stack.translate(0.0f, 0.5f, 0.0f);
        part.submit(stack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        stack.popPose();
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        float turn = -90.0f - state.yaw;
        // (aus der offenen Truhe fällt ihr eigener Schein auf das Gold)
        int light = state.lid > 0.05f ? LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), Math.round(13.0f * Math.min(1.0f, state.lid))), LightCoordsUtil.sky(state.lightCoords))
                : state.lightCoords;
        stack.pushPose();
        stack.rotate(Axis.YP.rotationDegrees(turn));
        stack.pushPose();
        stack.translate(0.0f, POLE_Y * P, 0.0f);
        stack.rotate(Axis.ZP.rotationDegrees(state.sway * 2.2f));
        stack.rotate(Axis.XP.rotationDegrees(state.sway * 1.4f));
        stack.translate(0.0f, -POLE_Y * P, 0.0f);
        part(state, state.box, stack, collector, light);
        if (!state.crate) {
            // der Deckel geht nach hinten auf
            stack.pushPose();
            stack.translate(0.0f, HINGE_Y * P, HINGE_Z * P);
            stack.rotate(Axis.XP.rotationDegrees(WIDE * state.lid));
            stack.translate(0.0f, 0.0f, -HINGE_Z * P);
            part(state, state.cover, stack, collector, light);
            stack.popPose();
        }
        stack.popPose();
        if (state.poles) {
            for (int side = -1; side <= 1; side += 2) {
                for (int half = 0; half < 2; half++) {
                    stack.pushPose();
                    stack.rotate(Axis.YP.rotationDegrees(half * 180.0f));
                    // (das Modell der halben Stange beginnt bei x = −8 und liegt bei y = 8)
                    stack.translate(16.0f * P, (POLE_Y - 8.0f) * P, side * SIDE * P);
                    part(state, state.pole, stack, collector, state.lightCoords);
                    stack.popPose();
                }
            }
        }
        if (state.openFor > 0.0f) {
            float glow = Math.min(1.0f, state.openFor / 14.0f) * state.lid;
            float pulse = 0.9f + 0.1f * Mth.sin(state.openFor * 0.21f);
            Vector3f right = new Vector3f(1.0f, 0.0f, 0.0f).rotate(camera.orientation).rotateY(-turn * Mth.DEG_TO_RAD);
            Vector3f up = new Vector3f(0.0f, 1.0f, 0.0f).rotate(camera.orientation).rotateY(-turn * Mth.DEG_TO_RAD);
            collector.submitCustomGeometry(stack, ColorGlow.GLOW, (pose, buffer) -> {
                Vector3f center = new Vector3f(0.0f, 0.85f, 0.0f);
                ColorGlow.halo(pose.pose(), buffer, center, right, up, 1.15f * pulse, ARGB.color(Math.round(46 * glow), 0xFFC050), 18);
                ColorGlow.halo(pose.pose(), buffer, center, right, up, 0.62f * pulse, ARGB.color(Math.round(70 * glow), 0xFFE090), 14);
                // Strahlen, die aus der Truhe nach oben stehen
                for (int i = 0; i < 7; i++) {
                    float x = (i - 3.0f) * 0.17f;
                    float lean = (i - 3.0f) * 0.11f + 0.03f * Mth.sin(state.openFor * 0.13f + i * 1.7f);
                    float high = 0.85f + 0.28f * Mth.sin(state.openFor * 0.17f + i * 2.3f);
                    int low = ARGB.color(Math.round(80 * glow), 0xFFD070);
                    int top = ARGB.color(0, 0xFFD070);
                    ColorGlow.quad(pose.pose(), buffer, new Vector3f(x - 0.05f, 0.62f, 0.0f), low, new Vector3f(x + 0.05f, 0.62f, 0.0f), low, new Vector3f(x + lean + 0.11f, 0.62f + high, 0.0f), top,
                            new Vector3f(x + lean - 0.11f, 0.62f + high, 0.0f), top);
                }
            });
            if (!state.gift.isEmpty()) {
                float rise = Math.clamp((state.openFor - 18.0f) / 16.0f, 0.0f, 1.0f);
                stack.pushPose();
                stack.translate(0.0f, 0.75f + 0.62f * rise * (2.0f - rise) + 0.04f * Mth.sin(state.openFor * 0.12f), 0.0f);
                stack.rotate(Axis.YP.rotationDegrees(state.openFor * 3.2f));
                float size = 1.1f * Math.max(0.05f, rise);
                stack.scale(size, size, size);
                state.gift.submit(stack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
                stack.popPose();
            }
        }
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }
}
