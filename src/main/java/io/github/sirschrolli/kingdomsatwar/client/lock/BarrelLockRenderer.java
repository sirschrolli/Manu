package io.github.sirschrolli.kingdomsatwar.client.lock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das kleine Vorhängeschloss am Deckel eines verschlossenen Fasses (seit 1.1). Ein Fass ohne Schloss zeichnet Minecraft allein, dann geschieht
 * hier nichts.
 */
public class BarrelLockRenderer implements BlockEntityRenderer<BarrelBlockEntity, BarrelLockRenderer.State> {
    private static final RenderType TYPE = RenderTypes.entityCutout(KingdomsAtWar.id("textures/entity/barrel_lock.png"));
    /** So weit sieht man es (Blöcke) – es ist nur ein paar Bildpunkte groß. */
    private static final int VIEW = 48;

    private final ModelPart lock = bake();

    public static class State extends BlockEntityRenderState {
        boolean locked;
        Direction facing = Direction.NORTH;
    }

    public BarrelLockRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** Gehäuse und Bügel, in Bildpunkten um die Mitte des Deckels; −z zeigt vom Fass weg. */
    private static ModelPart bake() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("lock", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.0f, -1.0f, -2.0f, 4, 4, 2)
                .texOffs(0, 6).addBox(-1.5f, -3.0f, -1.5f, 1, 2, 1)
                .texOffs(4, 6).addBox(0.5f, -3.0f, -1.5f, 1, 2, 1)
                .texOffs(8, 6).addBox(-1.5f, -4.0f, -1.5f, 3, 1, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BarrelBlockEntity barrel, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(barrel, state, partialTicks, cameraPosition, breakProgress);
        state.locked = BarrelLocks.locked(barrel) && barrel.getBlockState().hasProperty(BarrelBlock.FACING);
        if (state.locked) {
            state.facing = barrel.getBlockState().getValue(BarrelBlock.FACING);
            if (barrel.getLevel() != null) {
                // (im Fass selbst ist es dunkel: Es hängt außen und bekommt das Licht von davor)
                state.lightCoords = LightCoordsUtil.getLightCoords(barrel.getLevel(), barrel.getBlockPos().relative(state.facing));
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.locked) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        switch (state.facing) {
            case UP -> pose.rotate(Axis.XP.rotationDegrees(90.0f));
            case DOWN -> pose.rotate(Axis.XP.rotationDegrees(-90.0f));
            default -> pose.rotate(Axis.YP.rotationDegrees(180.0f - state.facing.toYRot()));
        }
        pose.translate(0.0f, 0.0f, -0.5f);
        pose.scale(-1.0f, -1.0f, 1.0f);
        collector.submitModelPart(this.lock, pose, TYPE, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return VIEW;
    }

    @Override
    public AABB getRenderBoundingBox(BarrelBlockEntity barrel) {
        BlockPos pos = barrel.getBlockPos();
        return new AABB(pos).inflate(0.2);
    }
}
