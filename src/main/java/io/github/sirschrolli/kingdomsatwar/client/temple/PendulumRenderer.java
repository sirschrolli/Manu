package io.github.sirschrolli.kingdomsatwar.client.temple;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.temple.PendulumBlock;
import io.github.sirschrolli.kingdomsatwar.temple.PendulumBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Pendelbeil im Schwung: vom Bronzelager unter dem Deckenstein hängt die eiserne Stange mit Bronzebändern, unten die Sichel – eine
 * Klinge aus Stahl, deren Schneide nach unten zeigt und hell blitzt. Alles schwingt um das Lager in der Ebene des Schwungs.
 *
 * <p>Gezeichnet in Blockeinheiten um das Lager; die Sichel liegt in der x-y-Ebene des Bildes (für die Achse Z um 90° gedreht).
 */
public class PendulumRenderer implements BlockEntityRenderer<PendulumBlockEntity, PendulumRenderer.State> {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/temple/pendulum.png");
    private static final RenderType TYPE = RenderTypes.entityCutout(TEXTURE);
    private static final float TEX = 32.0f;
    /** Die Sichel: so breit (halb) und in so vielen Streifen. */
    private static final float BLADE_HALF = 0.95f;
    private static final int SLICES = 11;

    public static class State extends BlockEntityRenderState {
        float angle;
        float reach;
        boolean alongZ;
        int bladeLight;
    }

    public PendulumRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PendulumBlockEntity pendulum, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(pendulum, state, partialTicks, cameraPosition, breakProgress);
        BlockState block = pendulum.getBlockState();
        BlockPos pos = pendulum.getBlockPos();
        if (!block.hasProperty(PendulumBlock.LENGTH)) {
            state.reach = 0.0f;
            return;
        }
        double time = pendulum.getLevel() == null ? 0.0 : pendulum.getLevel().getGameTime() + partialTicks;
        state.angle = PendulumBlockEntity.angle(pos, block, time);
        state.reach = PendulumBlockEntity.reach(block);
        state.alongZ = block.getValue(PendulumBlock.AXIS) == Direction.Axis.Z;
        Vec3 blade = PendulumBlockEntity.blade(pos, block, state.angle);
        state.bladeLight = pendulum.getLevel() == null ? state.lightCoords
                : LightCoordsUtil.getLightCoords(pendulum.getLevel(), BlockPos.containing(blade));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.reach <= 0.0f) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5f, -PendulumBlockEntity.PIVOT_DROP, 0.5f);
        if (state.alongZ) {
            pose.rotate(Axis.YP.rotationDegrees(-90.0f));
        }
        pose.rotate(Axis.ZP.rotation(state.angle));
        float reach = state.reach;
        int light = state.bladeLight;
        collector.submitCustomGeometry(pose, TYPE, (p, buffer) -> {
            // das Lager: eine Bronzerolle quer zum Schwung
            box(buffer, p, light, -0.1f, -0.1f, -0.16f, 0.1f, 0.1f, 0.16f, 4, 4, 8, 8);
            // die Stange, alle Block ein Bronzeband
            box(buffer, p, light, -0.06f, -(reach - 0.05f), -0.06f, 0.06f, 0.0f, 0.06f, 0, 0, 4, 16);
            for (float y = 0.9f; y < reach - 0.4f; y += 1.0f) {
                box(buffer, p, light, -0.085f, -y - 0.06f, -0.085f, 0.085f, -y + 0.06f, 0.085f, 4, 0, 8, 4);
            }
            // der Kragen, in dem die Klinge sitzt
            box(buffer, p, light, -0.13f, -reach + 0.02f, -0.1f, 0.13f, -reach + 0.22f, 0.1f, 4, 4, 8, 8);
            blade(buffer, p, light, reach);
        });
        pose.popPose();
    }

    /**
     * Die Sichel um (0, −reach): Streifen nebeneinander; die Unterkante (die Schneide) hängt in der Mitte am tiefsten, die Oberkante
     * wölbt sich leicht nach unten, zu den Spitzen hin wird die Klinge schmal. Unten ein heller Streifen: die Schneide, dünner als die
     * Klinge.
     */
    private static void blade(VertexConsumer buffer, PoseStack.Pose pose, int light, float reach) {
        float step = 2.0f * BLADE_HALF / SLICES;
        for (int i = 0; i < SLICES; i++) {
            float u0 = -BLADE_HALF + step * i;
            float u1 = u0 + step;
            float u = (u0 + u1) / 2.0f;
            float t = Math.abs(u) / BLADE_HALF;
            float bottom = -0.42f + 0.40f * t * t;
            float height = 0.3f * (1.0f - (float) Math.pow(t, 1.6)) + 0.07f;
            float y0 = -reach + bottom;
            float y1 = y0 + height;
            // Klinge (Stahl, nach oben dunkler) – pixelweise der passende Streifen der Textur
            int px = 8 + Math.round((u0 + BLADE_HALF) / (2.0f * BLADE_HALF) * 15.0f);
            box(buffer, pose, light, u0, y0 + 0.06f, -0.045f, u1, y1, 0.045f, px, 0, px + 1, 8);
            // die Schneide
            box(buffer, pose, light, u0, y0, -0.022f, u1, y0 + 0.07f, 0.022f, px, 8, px + 1, 10);
        }
    }

    /** Ein Quader (Blockeinheiten), alle Seiten mit demselben Ausschnitt der Textur (Pixel u0, v0 bis u1, v1). */
    private static void box(VertexConsumer buffer, PoseStack.Pose pose, int light, float x0, float y0, float z0, float x1, float y1, float z1,
            int pu0, int pv0, int pu1, int pv1) {
        float u0 = pu0 / TEX;
        float v0 = pv0 / TEX;
        float u1 = pu1 / TEX;
        float v1 = pv1 / TEX;
        face(buffer, pose, light, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, u0, v0, u1, v1, 0, 0, -1);
        face(buffer, pose, light, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, u0, v0, u1, v1, 0, 0, 1);
        face(buffer, pose, light, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, u0, v0, u1, v1, -1, 0, 0);
        face(buffer, pose, light, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, u0, v0, u1, v1, 1, 0, 0);
        face(buffer, pose, light, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, 0, 1, 0);
        face(buffer, pose, light, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, 0, -1, 0);
    }

    private static void face(VertexConsumer buffer, PoseStack.Pose pose, int light, float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz, float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        vertex(buffer, pose, ax, ay, az, u0, v1, light, nx, ny, nz);
        vertex(buffer, pose, bx, by, bz, u0, v0, light, nx, ny, nz);
        vertex(buffer, pose, cx, cy, cz, u1, v0, light, nx, ny, nz);
        vertex(buffer, pose, dx, dy, dz, u1, v1, light, nx, ny, nz);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, float nx,
            float ny, float nz) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(PendulumBlockEntity pendulum) {
        BlockPos pos = pendulum.getBlockPos();
        BlockState state = pendulum.getBlockState();
        float reach = state.hasProperty(PendulumBlock.LENGTH) ? PendulumBlockEntity.reach(state) : 4.0f;
        double side = Mth.sin(PendulumBlockEntity.AMPLITUDE) * reach + 1.2;
        return new AABB(pos.getX() + 0.5 - side, pos.getY() - reach - 1.0, pos.getZ() + 0.5 - side, pos.getX() + 0.5 + side, pos.getY() + 1.0,
                pos.getZ() + 0.5 + side);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
