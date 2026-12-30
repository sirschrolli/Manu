package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlockEntity;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Was auf dem Küchenregal steht (2.0): Speisen und Gefäße als kleine 3D-Dinge, alles andere aufrecht angelehnt. */
public class ShelfRenderer implements BlockEntityRenderer<ShelfBlockEntity, ShelfRenderer.State> {
    /** So breit und so hoch (Bildpunkte) darf es auf seinem Platz höchstens sein. */
    private static final float WIDE = 4.7f;
    private static final float[] HIGH = {5.4f, 5.2f};
    private static final float[] BOARDS = {2.98f, 10.38f};

    private final ItemModelResolver items;

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState[] things = new ItemStackRenderState[ShelfBlockEntity.SLOTS];
        final float[] sizes = new float[ShelfBlockEntity.SLOTS];
        final boolean[] stands = new boolean[ShelfBlockEntity.SLOTS];
        float facing;
    }

    public ShelfRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ShelfBlockEntity shelf, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(shelf, state, partialTicks, cameraPosition, breakProgress);
        Level level = shelf.getLevel();
        state.facing = 180.0f - shelf.getBlockState().getValue(ShelfBlock.FACING).toYRot();
        for (int slot = 0; slot < ShelfBlockEntity.SLOTS; slot++) {
            ItemStack stack = shelf.getItem(slot);
            if (stack.isEmpty()) {
                state.things[slot] = null;
                continue;
            }
            if (state.things[slot] == null) {
                state.things[slot] = new ItemStackRenderState();
            }
            this.items.updateForTopItem(state.things[slot], stack, ItemDisplayContext.NONE, level, null, slot);
            Served served = Served.of(stack);
            float high = HIGH[slot / ShelfBlockEntity.COLUMNS];
            state.stands[slot] = served != null;
            state.sizes[slot] = served != null ? Math.min(WIDE / Math.max(1.0f, served.width()), high / Math.max(1.0f, served.height())) : WIDE / 16.0f;
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5f, 0.0f, 0.5f);
        pose.rotate(Axis.YP.rotationDegrees(state.facing));
        pose.translate(-0.5f, 0.0f, -0.5f);
        for (int slot = 0; slot < ShelfBlockEntity.SLOTS; slot++) {
            if (state.things[slot] == null) {
                continue;
            }
            int column = slot % ShelfBlockEntity.COLUMNS;
            int row = slot / ShelfBlockEntity.COLUMNS;
            pose.pushPose();
            // (vorn ist Norden: von links nach rechts gesehen läuft x von 16 nach 0)
            pose.translate((13.2f - column * 5.2f) / 16.0f, BOARDS[row] / 16.0f, 12.7f / 16.0f);
            if (state.stands[slot]) {
                pose.rotate(Axis.YP.rotationDegrees((slot * 53) % 31 - 15.0f));
            } else {
                pose.rotate(Axis.YP.rotationDegrees(180.0f));
                pose.rotate(Axis.XP.rotationDegrees(-9.0f));
            }
            float size = state.sizes[slot];
            pose.scale(size, size, size);
            pose.translate(0.0f, 0.5f, 0.0f);
            state.things[slot].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}
