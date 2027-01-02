package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingBlockEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Der gedeckte Tisch (2.0): jede Speise als 3D-Modell an ihrem Platz, große Platten so weit gegessen, wie sie es sind. */
public class ServingRenderer implements BlockEntityRenderer<ServingBlockEntity, ServingRenderer.State> {
    private final ItemModelResolver items;

    /** Eine Speise, wie sie dieses Bild zeigt. */
    static final class Shown {
        final ItemStackRenderState item = new ItemStackRenderState();
        float x;
        float z;
        float yaw;
        float scale;
    }

    public static class State extends BlockEntityRenderState {
        final List<Shown> dishes = new ArrayList<>();
        int count;
    }

    public ServingRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ServingBlockEntity table, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(table, state, partialTicks, cameraPosition, breakProgress);
        int seed = (int) table.getBlockPos().asLong();
        state.count = 0;
        for (ServingBlockEntity.Place place : table.places()) {
            if (state.dishes.size() <= state.count) {
                state.dishes.add(new Shown());
            }
            Shown shown = state.dishes.get(state.count);
            ItemStack stack = place.stack();
            if (place.eaten() > 0) {
                stack = stack.copy();
                stack.set(Kitchen.DISH_EATEN.get(), place.eaten());
            }
            // (ohne eigene Haltung: das Modell steht aufrecht im Block, der Boden bei 0)
            this.items.updateForTopItem(shown.item, stack, ItemDisplayContext.NONE, table.getLevel(), null, seed + state.count);
            Served served = place.served();
            shown.x = place.x();
            shown.z = place.z();
            shown.yaw = place.yaw();
            shown.scale = served == null ? 0.5f : served.scale();
            state.count++;
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.count; i++) {
            Shown shown = state.dishes.get(i);
            pose.pushPose();
            pose.translate(shown.x / 16.0f, shown.scale * 0.5f + 0.001f, shown.z / 16.0f);
            pose.rotate(Axis.YP.rotationDegrees(shown.yaw));
            pose.scale(shown.scale, shown.scale, shown.scale);
            shown.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
