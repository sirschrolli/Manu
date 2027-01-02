package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlock;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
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
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Schlägt die Namen der Gefallenen in die Bronzeplatte einer {@link MemorialTabletBlock Tafel} und legt die Blumen davor (seit 2.0, Teil 10). */
public class MemorialTabletRenderer implements BlockEntityRenderer<MemorialTabletBlockEntity, MemorialTabletRenderer.State> {
    /** Die Platte: so breit (Blöcke) darf eine Zeile werden. */
    private static final float WIDTH = 0.72f;
    private static final float SCALE = 1.0f / 104.0f;
    private static final int GOLD = 0xFFFFE29A;
    private static final int NAME = 0xFFF2D9A4;
    private static final int PALE = 0xFFC9AC78;

    /** Eine Zeile: der Text, seine Farbe, wie groß, und wo ihre Oberkante liegt (Blöcke unter der Oberkante der Tafel). */
    private record Line(FormattedCharSequence text, int width, int color, float scale, float y) {}

    /** Eine Blume, wie sie liegt. */
    private static final class Flower {
        private final ItemStackRenderState item = new ItemStackRenderState();
        private float x;
        private float z;
        private float turn;
    }

    public static class State extends BlockEntityRenderState {
        private float yaw;
        private final List<Line> lines = new ArrayList<>();
        private final List<Flower> flowers = new ArrayList<>();
        private int drop;
    }

    private final Font font;
    private final ItemModelResolver items;

    public MemorialTabletRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MemorialTabletBlockEntity tablet, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tablet, state, partialTicks, cameraPosition, breakProgress);
        var block = tablet.getBlockState();
        state.yaw = (block.hasProperty(MemorialTabletBlock.FACING) ? block.getValue(MemorialTabletBlock.FACING) : Direction.NORTH).toYRot();
        // (im Block selbst ist es finster: Es zählt das Licht davor)
        if (tablet.getLevel() != null && block.hasProperty(MemorialTabletBlock.FACING)) {
            state.lightCoords = LightCoordsUtil.getLightCoords(tablet.getLevel(), tablet.getBlockPos().relative(block.getValue(MemorialTabletBlock.FACING)));
        }
        state.lines.clear();
        float y = 0.16f;
        if (tablet.page() == 0) {
            this.line(state, Component.translatable("gui.kingdomsatwar.fallen.heading").withStyle(ChatFormatting.BOLD), GOLD, 1.0f, y);
            y += 0.115f;
            if (tablet.total() > 0) {
                this.line(state, Component.translatable(tablet.total() == 1 ? "gui.kingdomsatwar.fallen.one" : "gui.kingdomsatwar.fallen.count", tablet.total()), PALE, 0.8f, y);
            }
            y += 0.14f;
            if (tablet.names().isEmpty()) {
                this.line(state, Component.translatable("gui.kingdomsatwar.fallen.nobody"), NAME, 0.9f, 0.50f);
            }
        }
        // alle Namen einer Tafel gleich groß, wie aus einer Hand
        float size = 0.86f;
        for (Component name : tablet.names()) {
            size = Math.min(size, WIDTH / (Math.max(1, this.font.width(name)) * SCALE));
        }
        for (Component name : tablet.names()) {
            this.line(state, name, NAME, size, y);
            y += 0.103f;
        }
        state.flowers.clear();
        state.drop = tablet.drop();
        int i = 0;
        for (ItemStack stack : tablet.flowers()) {
            Flower flower = new Flower();
            this.items.updateForTopItem(flower.item, stack, ItemDisplayContext.FIXED, tablet.getLevel(), null, i);
            int seed = tablet.getBlockPos().hashCode() * 31 + i * 7919;
            flower.x = -0.34f + 0.136f * i;
            flower.z = 0.20f + 0.10f * ((seed >>> 4 & 7) / 7.0f);
            flower.turn = -24.0f + 48.0f * ((seed >>> 9 & 15) / 15.0f);
            state.flowers.add(flower);
            i++;
        }
    }

    private void line(State state, Component text, int color, float scale, float y) {
        int width = this.font.width(text);
        float fit = Math.min(scale, WIDTH / (width * SCALE));
        state.lines.add(new Line(text.getVisualOrderText(), width, color, fit, y + (1.0f - fit) * 4.0f * SCALE));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5f, 0.0f, 0.5f);
        pose.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw));
        for (Line line : state.lines) {
            pose.pushPose();
            pose.translate(0.0f, 1.0f - line.y, -0.502f);
            pose.rotate(Axis.YP.rotationDegrees(180.0f));
            pose.scale(SCALE * line.scale, -SCALE * line.scale, SCALE);
            collector.submitText(pose, -line.width / 2.0f, 0.0f, line.text, false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, line.color, 0, 0);
            pose.popPose();
        }
        for (Flower flower : state.flowers) {
            pose.pushPose();
            pose.translate(flower.x, 0.03f - state.drop, -0.5f - flower.z);
            pose.rotate(Axis.YP.rotationDegrees(flower.turn));
            pose.rotate(Axis.XP.rotationDegrees(90.0f));
            pose.scale(0.46f, 0.46f, 0.46f);
            flower.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}
