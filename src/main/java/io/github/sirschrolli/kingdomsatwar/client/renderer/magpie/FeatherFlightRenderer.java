package io.github.sirschrolli.kingdomsatwar.client.renderer.magpie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.magpie.FeatherFlightEntity;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Die Feder im Flug (seit 2.0): Der Kiel zeigt nach vorn, sie wiegt sich und dreht sich am Ende noch einmal um sich selbst. */
public class FeatherFlightRenderer extends EntityRenderer<FeatherFlightEntity, FeatherFlightRenderer.State> {
    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public Vec3 at = Vec3.ZERO;
        public float yaw;
        public float lean;
        public float spin;
        public float size;
        public int light;
    }

    private final ItemModelResolver items;

    public FeatherFlightRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(FeatherFlightEntity entity, float partialTicks) {
        return new AABB(entity.position(), entity.position().add(entity.way())).inflate(3.0);
    }

    @Override
    public void extractRenderState(FeatherFlightEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        Vec3 at = entity.place(partialTicks);
        Vec3 way = entity.place(partialTicks + 0.6f).subtract(entity.place(partialTicks - 0.6f));
        float u = entity.done(partialTicks);
        state.at = at.subtract(state.x, state.y, state.z);
        state.yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0f;
        state.lean = Mth.lerp(Mth.clamp((u - 0.66f) / 0.2f, 0.0f, 1.0f), 62.0f, 14.0f);
        state.spin = (u > 0.66f ? (u - 0.66f) * 1_400.0f : 0.0f) + Mth.sin(u * 26.0f) * 24.0f;
        state.size = (0.6f + 0.5f * Mth.clamp(u / 0.5f, 0.0f, 1.0f)) * Mth.clamp(Math.min(u / 0.05f, (1.0f - u) / 0.06f), 0.0f, 1.0f);
        int light = LightCoordsUtil.getLightCoords(entity.level(), BlockPos.containing(at));
        state.light = LightCoordsUtil.pack(Math.max(13, LightCoordsUtil.block(light)), LightCoordsUtil.sky(light));                                  // sie schimmert, auch bei Nacht
        this.items.updateForTopItem(state.item, new ItemStack(MagpieGuild.FEATHER.get()), ItemDisplayContext.NONE, entity.level(), null, 0);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.size > 0.01f) {
            stack.pushPose();
            stack.translate(state.at.x, state.at.y, state.at.z);
            stack.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw));
            stack.rotate(Axis.XP.rotationDegrees(state.lean));                                 // die Spitze nach hinten
            stack.rotate(Axis.YP.rotationDegrees(state.spin));
            stack.scale(state.size, state.size, state.size);
            state.item.submit(stack, collector, state.light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            stack.popPose();
        }
        super.submit(state, stack, collector, camera);
    }
}
