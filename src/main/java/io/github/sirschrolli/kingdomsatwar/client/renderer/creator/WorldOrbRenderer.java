package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorShotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.WorldOrbEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Die Weltkugel neben der Schulter eines Spielers (seit 2.0): Wolken, Reif und Mond ziehen um sie; rollt sie, wird sie riesig, und Reif und Mond bleiben zurück. */
public class WorldOrbRenderer extends EntityRenderer<WorldOrbEntity, WorldOrbRenderer.State> {
    private static final int BRIGHT = 0xF000F0;
    private static final Identifier BODY = KingdomsAtWar.id("textures/entity/creator/weltkugel.png");
    private static final Identifier GLOW = KingdomsAtWar.id("textures/entity/creator/weltkugel_glow.png");
    /** Halbmesser der Kugel im Netz (Modelleinheiten). */
    private static final float RADIUS = 9.6f;

    public static class State extends EntityRenderState {
        Vec3 offset = Vec3.ZERO;
        float size;
        float spin;
        float yaw;
        boolean rolls;
        int shine;
        @Nullable CreatorStance stance;
    }

    private final Map<WorldOrbEntity, CreatorStance> stances = new WeakHashMap<>();
    private final CreatorMesh mesh = new CreatorMesh();

    public WorldOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(WorldOrbEntity entity, float partialTicks) {
        return new AABB(entity.shown, entity.shown).inflate(Math.max(1.2, entity.size * 1.6));
    }

    @Override
    public void extractRenderState(WorldOrbEntity orb, State state, float partialTicks) {
        super.extractRenderState(orb, state, partialTicks);
        state.offset = orb.shownOld.lerp(orb.shown, partialTicks).subtract(orb.getPosition(partialTicks));
        state.size = Mth.lerp(partialTicks, orb.sizeOld, orb.size);
        state.spin = Mth.lerp(partialTicks, orb.spinOld, orb.spin);
        Vec3 way = orb.shown.subtract(orb.shownOld);
        state.rolls = orb.mode() == WorldOrbEntity.ROLL;
        if (way.horizontalDistanceSqr() > 1.0e-4) {
            state.yaw = (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG);
        }
        state.shine = CreatorShotEntity.COLORS[orb.next().ordinal() - CreatorShotEntity.Kind.EMBER.ordinal()];
        CreatorStance stance = this.stances.computeIfAbsent(orb, o -> new CreatorStance(CreatorShape.of("weltkugel")));
        float t = state.ageInTicks;
        float rings = Mth.clamp(1.6f - state.size, 0.0f, 1.0f);
        CreatorWareRenderer.pose("weltkugel", stance, t, true);
        for (int b = 0; b < stance.shape.bones.length; b++) {
            String name = stance.shape.bones[b].name();
            stance.shown[b] = !(name.equals("ring") || name.equals("mond")) || rings > 0.05f;
        }
        state.stance = stance;
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poses, collector, camera);
        CreatorStance stance = state.stance;
        if (stance == null || state.size <= 0.02f) {
            return;
        }
        float t = state.ageInTicks;
        poses.pushPose();
        poses.translate(state.offset.x, state.offset.y, state.offset.z);
        // der Schein verrät, welche Welt als Nächstes fliegt
        DivineShotRenderer.billboard(poses, collector, camera, DivineShotRenderer.GLOW_DISC, state.size * (2.5f + 0.15f * Mth.sin(t * 0.15f)),
                ARGB.color(state.rolls ? 120 : 84, state.rolls ? 0x9AD8FF : state.shine), 0.0f);
        if (state.rolls) {
            poses.rotate(Axis.YP.rotationDegrees(state.yaw));
            poses.rotate(Axis.XP.rotationDegrees(state.spin));
        }
        poses.rotate(Axis.XP.rotationDegrees(180.0f));
        float unit = state.size * 8.0f / RADIUS;
        poses.scale(unit, unit, unit);
        int light = state.lightCoords;
        collector.submitCustomGeometry(poses, RenderTypes.entityCutout(BODY), (pose, buffer) -> this.mesh.draw(stance, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, -1));
        collector.order(1).submitCustomGeometry(poses, RenderTypes.eyes(GLOW), (pose, buffer) -> this.mesh.draw(stance, true, pose, buffer, BRIGHT, OverlayTexture.NO_OVERLAY,
                ARGB.color(215, 0xFFFFFF)));
        poses.popPose();
    }
}
