package io.github.sirschrolli.kingdomsatwar.client.trade;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlock;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlockEntity;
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

/**
 * Was auf der Theke des Marktstands liegt (seit 2.3): bis zu sechs Waren aus der Auslage in zwei Reihen – von einem großen
 * Stapel ein kleines Häufchen –, und hinten rechts ein Türmchen Münzen, wenn etwas in der Kasse ist.
 */
public class MarketStallRenderer implements BlockEntityRenderer<MarketStallBlockEntity, MarketStallRenderer.State> {
    /** So viele Waren liegen auf der Theke. */
    static final int SHOWN = 6;
    /** Die Tischplatte (Pixel) und die Plätze darauf (Pixel von links und von vorn), wie im Modell. */
    private static final float TOP = 12.5f;
    private static final float[] X = {4.0f, 8.0f, 12.0f, 4.5f, 8.0f, 11.5f};
    private static final float[] Z = {3.6f, 3.4f, 3.6f, 6.9f, 7.1f, 6.9f};
    private static final float SCALE = 0.3f;
    private static final float SERVED_SCALE = 0.27f;

    private final ItemModelResolver items;

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState[] goods = new ItemStackRenderState[SHOWN];
        final int[] counts = new int[SHOWN];
        /** Blöcke (Kürbis, Heuballen, Melone) stehen, alles andere liegt flach. */
        final boolean[] standing = new boolean[SHOWN];
        /** Speisen stehen als 3D-Modell auf der Theke (seit 2.0). */
        final boolean[] served = new boolean[SHOWN];
        final ItemStackRenderState coin = new ItemStackRenderState();
        int coins;
        int shown;
        float facing;

        public State() {
            for (int i = 0; i < SHOWN; i++) {
                this.goods[i] = new ItemStackRenderState();
            }
        }
    }

    public MarketStallRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MarketStallBlockEntity stall, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(stall, state, partialTicks, cameraPosition, breakProgress);
        state.facing = stall.getBlockState().getValue(MarketStallBlock.FACING).toYRot();
        int seed = (int) stall.getBlockPos().asLong();
        state.shown = 0;
        for (int i = 0; i < MarketStallBlockEntity.GOODS && state.shown < SHOWN; i++) {
            ItemStack stack = stall.items().get(i);
            if (stack.isEmpty()) {
                continue;
            }
            state.served[state.shown] = io.github.sirschrolli.kingdomsatwar.kitchen.Served.of(stack) != null;
            this.items.updateForTopItem(state.goods[state.shown], stack, state.served[state.shown] ? ItemDisplayContext.NONE : ItemDisplayContext.FIXED, stall.getLevel(), null, seed + i);
            state.counts[state.shown] = stack.getCount();
            state.standing[state.shown] = stack.getItem() instanceof net.minecraft.world.item.BlockItem;
            state.shown++;
        }
        // die größte Münze in der Kasse, und wie hoch das Türmchen ist
        ItemStack coin = ItemStack.EMPTY;
        int coins = 0;
        for (int slot = MarketStallBlockEntity.GOLD; slot <= MarketStallBlockEntity.BRONZE; slot++) {
            ItemStack stack = stall.items().get(slot);
            if (!stack.isEmpty()) {
                if (coin.isEmpty()) {
                    coin = stack;
                }
                coins += stack.getCount();
            }
        }
        state.coins = coin.isEmpty() ? 0 : Math.min(4, 1 + coins / 8);
        this.items.updateForTopItem(state.coin, coin, ItemDisplayContext.FIXED, stall.getLevel(), null, seed);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.shown; i++) {
            // ein großer Stapel liegt als Häufchen: zwei oder drei übereinander, leicht verdreht
            int layers = state.counts[i] >= 32 ? 3 : state.counts[i] >= 8 ? 2 : 1;
            for (int layer = 0; layer < layers; layer++) {
                pose.pushPose();
                pose.translate(0.5f, 0.0f, 0.5f);
                // das Modell blickt nach Norden; gedreht wie der Blockzustand
                pose.rotate(Axis.YP.rotationDegrees(180.0f - state.facing));
                if (state.served[i]) {
                    // ein Gericht, ein Laib, ein Krug: steht auf der Theke, vom selben mehr daneben und dahinter
                    pose.translate(X[i] / 16.0f - 0.5f + (layer - (layers - 1) * 0.5f) * 0.075f, TOP / 16.0f + SERVED_SCALE * 0.5f, Z[i] / 16.0f - 0.5f + (layer % 2) * 0.07f);
                    pose.rotate(Axis.YP.rotationDegrees(180.0f + (i * 37) % 30 - 15.0f + layer * 41.0f));
                    pose.scale(SERVED_SCALE, SERVED_SCALE, SERVED_SCALE);
                    state.goods[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                    pose.popPose();
                    continue;
                }
                if (state.standing[i]) {
                    // ein Block steht auf der Platte (im Rahmen halb so groß, also 0,15 Blöcke hoch); ein großer Stapel türmt sich
                    if (layer > 0) {
                        pose.popPose();
                        break;
                    }
                    pose.translate(X[i] / 16.0f - 0.5f, TOP / 16.0f + 0.075f, Z[i] / 16.0f - 0.5f);
                    pose.rotate(Axis.YP.rotationDegrees(((i * 37) % 30) - 15.0f));
                } else {
                    pose.translate(X[i] / 16.0f - 0.5f + layer * 0.02f, (TOP + 0.3f) / 16.0f + layer * 0.02f, Z[i] / 16.0f - 0.5f - layer * 0.015f);
                    pose.rotate(Axis.YP.rotationDegrees(((i * 37) % 40) - 20.0f + layer * 23.0f));
                    pose.rotate(Axis.XP.rotationDegrees(90.0f));
                }
                pose.scale(SCALE, SCALE, SCALE);
                state.goods[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
        for (int c = 0; c < state.coins; c++) {
            pose.pushPose();
            pose.translate(0.5f, 0.0f, 0.5f);
            pose.rotate(Axis.YP.rotationDegrees(180.0f - state.facing));
            pose.translate(13.3f / 16.0f - 0.5f + (c % 2) * 0.01f, (TOP + 0.2f) / 16.0f + c * 0.012f, 8.2f / 16.0f - 0.5f);
            pose.rotate(Axis.YP.rotationDegrees(c * 41.0f));
            pose.rotate(Axis.XP.rotationDegrees(90.0f));
            pose.scale(0.18f, 0.18f, 0.18f);
            state.coin.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
