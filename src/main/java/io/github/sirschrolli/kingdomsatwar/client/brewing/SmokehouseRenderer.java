package io.github.sirschrolli.kingdomsatwar.client.brewing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was in der Räucherkammer hängt (seit 2.2): bis zu neun Stücke an drei Stangen, zur Tür gedreht – man sieht sie durch die
 * Spalten der Lamellen.
 */
public class SmokehouseRenderer implements BlockEntityRenderer<SmokehouseBlockEntity, SmokehouseRenderer.State> {
    private final ItemModelResolver items;

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState[] hanging = new ItemStackRenderState[SmokehouseBlockEntity.SLOTS];
        final boolean[] present = new boolean[SmokehouseBlockEntity.SLOTS];
        float facing;

        public State() {
            for (int i = 0; i < this.hanging.length; i++) {
                this.hanging[i] = new ItemStackRenderState();
            }
        }
    }

    public SmokehouseRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SmokehouseBlockEntity smokehouse, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(smokehouse, state, partialTicks, cameraPosition, breakProgress);
        Direction facing = smokehouse.getBlockState().getValue(SmokehouseBlock.FACING);
        state.facing = facing.toYRot();
        int seed = (int) smokehouse.getBlockPos().asLong();
        for (int i = 0; i < SmokehouseBlockEntity.SLOTS; i++) {
            ItemStack stack = smokehouse.items().get(i);
            state.present[i] = !stack.isEmpty();
            this.items.updateForTopItem(state.hanging[i], stack, ItemDisplayContext.FIXED, smokehouse.getLevel(), null, seed + i);
        }
    }

    /** Höhe (Pixel) und Tiefe (Pixel von vorn) der drei Stangen, wie im Modell; vorn hängt es am tiefsten. */
    private static final float[] ROD_HEIGHT = {12.75f, 12.0f, 11.25f};
    private static final float[] ROD_DEPTH = {11.2f, 8.0f, 4.8f};
    private static final float SCALE = 0.31f;

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < SmokehouseBlockEntity.SLOTS; i++) {
            if (!state.present[i]) {
                continue;
            }
            int row = i / 3;
            int col = i % 3;
            pose.pushPose();
            pose.translate(0.5f, 0.0f, 0.5f);
            // das Modell blickt nach Norden; gedreht wie der Blockzustand
            pose.rotate(Axis.YP.rotationDegrees(180.0f - state.facing));
            float x = (col - 1) * 0.25f;
            // das Stück hängt mit der Oberkante an der Stange
            float y = (ROD_HEIGHT[row] - SCALE * 8.0f) / 16.0f;
            float z = ROD_DEPTH[row] / 16.0f - 0.5f + (col - 1) * 0.025f;
            pose.translate(x, y, z);
            pose.rotate(Axis.ZP.rotationDegrees((col - 1) * 5.0f));
            pose.scale(SCALE, SCALE, SCALE);
            state.hanging[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
