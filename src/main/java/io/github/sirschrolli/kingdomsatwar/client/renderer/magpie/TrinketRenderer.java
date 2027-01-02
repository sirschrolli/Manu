package io.github.sirschrolli.kingdomsatwar.client.renderer.magpie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.magpie.BellStringBlock;
import io.github.sirschrolli.kingdomsatwar.magpie.TrinketBlock;
import io.github.sirschrolli.kingdomsatwar.magpie.TrinketBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Löffel, Schlüssel, Münzen an der Schnur und die Glöckchen (seit 2.0): Sie drehen sich im Wind, und wer anstößt, bringt sie ins Schwingen. */
public class TrinketRenderer implements BlockEntityRenderer<TrinketBlockEntity, TrinketRenderer.State> {
    public static class State extends BlockEntityRenderState {
        private @Nullable ItemStackRenderState item;
        /** Glöckchen: quer über den Weg gespannt; {@code along}: von Norden nach Süden. */
        private boolean bells;
        private boolean along;
        private float twist;
        private float swing;
        private float sway;
    }

    private final ItemModelResolver items;
    private final @Nullable ItemStackRenderState[] parts = new ItemStackRenderState[TrinketBlock.KINDS + 1];

    public TrinketRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    private ItemStackRenderState part(int kind, Level level) {
        ItemStackRenderState part = this.parts[kind];
        if (part == null) {
            part = FairParts.part(this.items, kind == TrinketBlock.KINDS ? "tand_glocke" : "tand_" + kind, level);
            this.parts[kind] = part;
        }
        return part;
    }

    @Override
    public void extractRenderState(TrinketBlockEntity block, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(block, state, partialTicks, cameraPosition, breakProgress);
        Level level = block.getLevel();
        if (level == null) {
            state.item = null;
            return;
        }
        BlockPos pos = block.getBlockPos();
        state.bells = block.getBlockState().getBlock() instanceof BellStringBlock;
        state.along = state.bells && block.getBlockState().getValue(BellStringBlock.AXIS) == Direction.Axis.Z;
        state.item = this.part(state.bells ? TrinketBlock.KINDS : TrinketBlock.kind(pos), level);
        float seed = (pos.getX() * 31 + pos.getY() * 17 + pos.getZ() * 47 & 1023) * 0.37f;
        float time = (float) (level.getGameTime() % 24_000L) + partialTicks;
        float since = block.since(partialTicks);
        float hit = since < 90.0f ? (float) Math.exp(-since / 20.0f) : 0.0f;
        state.twist = Mth.sin(time * 0.021f + seed) * 42.0f + Mth.sin(time * 0.047f + seed * 2.0f) * 16.0f + hit * Mth.sin(since * 0.5f) * 60.0f;
        state.swing = Mth.sin(time * 0.052f + seed) * 2.4f + hit * Mth.sin(since * 0.62f) * 24.0f;
        state.sway = Mth.sin(time * 0.041f + seed * 1.7f) * 2.4f + hit * Mth.sin(since * 0.53f + 0.8f) * 12.0f;
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item == null) {
            return;
        }
        stack.pushPose();
        stack.translate(0.5f, 1.0f, 0.5f);
        if (state.bells) {
            if (state.along) {
                stack.rotate(Axis.YP.rotationDegrees(90.0f));
            }
            stack.translate(0.0f, -0.08f, 0.0f);
            stack.rotate(Axis.XP.rotationDegrees(state.swing * 1.3f));
            stack.translate(0.0f, 0.08f, 0.0f);
        } else {
            stack.rotate(Axis.XP.rotationDegrees(state.swing));
            stack.rotate(Axis.ZP.rotationDegrees(state.sway));
            stack.rotate(Axis.YP.rotationDegrees(state.twist));
        }
        stack.translate(0.0f, -0.5f, 0.0f);
        state.item.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        stack.popPose();
    }
}
