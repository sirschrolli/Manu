package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonTrophyBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonTrophyBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der kleine Endgegner auf seiner Trophäe (seit 3.2.5): sein eigenes Bild – dasselbe Modell, dieselbe Rüstung –, so verkleinert, dass er
 * eine gute Handbreit über dem Sockel aufragt, dem zugewandt, der die Trophäe aufstellte. Er lebt ein wenig: Er atmet, Umhang und
 * Ketten bewegen sich, wie sie es im Dungeon taten (die Zeit der Welt treibt seine Bewegungen).
 */
public class DungeonTrophyRenderer implements BlockEntityRenderer<DungeonTrophyBlockEntity, DungeonTrophyRenderer.State> {
    /** So hoch ragt der kleine Gegner über den Sockel (Blöcke). */
    static final float HEIGHT = 0.66f;

    private final EntityRenderDispatcher entities;

    public static class State extends BlockEntityRenderState {
        @Nullable EntityRenderState statue;
        float scale;
    }

    public DungeonTrophyRenderer(BlockEntityRendererProvider.Context context) {
        this.entities = context.entityRenderer();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DungeonTrophyBlockEntity trophy, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(trophy, state, partialTicks, cameraPosition, breakProgress);
        state.statue = null;
        Level level = trophy.getLevel();
        if (level == null) {
            return;
        }
        Entity statue = trophy.statue(level);
        if (statue == null) {
            return;
        }
        Direction facing = trophy.getBlockState().hasProperty(DungeonTrophyBlock.FACING) ? trophy.getBlockState().getValue(DungeonTrophyBlock.FACING)
                : Direction.SOUTH;
        float yaw = facing.toYRot();
        BlockPos pos = trophy.getBlockPos();
        statue.setPos(pos.getX() + 0.5, pos.getY() + DungeonTrophyBlock.PEDESTAL / 16.0, pos.getZ() + 0.5);
        statue.setOldPosAndRot();
        statue.setYRot(yaw);
        statue.yRotO = yaw;
        statue.setXRot(0.0f);
        statue.xRotO = 0.0f;
        if (statue instanceof LivingEntity living) {
            living.setYBodyRot(yaw);
            living.yBodyRotO = yaw;
            living.setYHeadRot(yaw);
            living.yHeadRotO = yaw;
        }
        // die Zeit der Welt treibt seine Bewegungen (jede Trophäe ein wenig versetzt)
        statue.tickCount = (int) (level.getGameTime() % 24000L) + (int) (pos.asLong() & 63L);
        state.statue = this.entities.extractEntity(statue, partialTicks);
        state.statue.lightCoords = state.lightCoords;
        state.scale = HEIGHT / Math.max(0.5f, statue.getBbHeight());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.statue == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5f, DungeonTrophyBlock.PEDESTAL / 16.0f, 0.5f);
        pose.scale(state.scale, state.scale, state.scale);
        this.entities.submit(state.statue, camera, 0.0, 0.0, 0.0, pose, collector);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(DungeonTrophyBlockEntity trophy) {
        BlockPos pos = trophy.getBlockPos();
        return new AABB(pos.getX() - 0.5, pos.getY(), pos.getZ() - 0.5, pos.getX() + 1.5, pos.getY() + 1.5, pos.getZ() + 1.5);
    }
}
