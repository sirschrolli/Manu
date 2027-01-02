package io.github.sirschrolli.kingdomsatwar.client.renderer.magpie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.renderer.festival.FairParts;
import io.github.sirschrolli.kingdomsatwar.magpie.FlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Zeichnet die Elstern (seit 2.0; Modelle aus tools/kueche/diebe.py): Leib, je Seite Arm und Handschwinge, und einen, der sitzt. */
public class FlockRenderer extends EntityRenderer<FlockEntity, FlockRenderer.State> {
    /** So groß sind sie im Spiel (die Modelle sind doppelt so groß gebaut). */
    private static final float SCALE = 0.58f;
    /** Wo die Flügel am Leib sitzen und wo am Arm die Schwinge (Punkte, von der Mitte des Modells aus). */
    private static final float SHOULDER_X = 1.6f;
    private static final float SHOULDER_Y = 1.1f;
    private static final float SHOULDER_Z = -1.7f;
    private static final float ELBOW = 6.0f;

    /** Ein Vogel, wie er gerade fliegt oder sitzt (von der Mitte des Schwarms aus). */
    private record Shape(Vec3 at, float yaw, float pitch, float roll, float flap, float beat, boolean sits, float size, int light) {}

    public static class State extends EntityRenderState {
        final List<Shape> birds = new ArrayList<>();
    }

    private final ItemModelResolver items;
    private @Nullable ItemStackRenderState body;
    private @Nullable ItemStackRenderState sitting;
    private final ItemStackRenderState[] arms = new ItemStackRenderState[2];
    private final ItemStackRenderState[] hands = new ItemStackRenderState[2];

    public FlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.0f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(FlockEntity entity, float partialTicks) {
        return entity.seen();
    }

    private void load(Level level) {
        if (this.body == null) {
            this.body = FairParts.part(this.items, "vogel_fliegt", level);
            this.sitting = FairParts.part(this.items, "vogel_sitzt", level);
            this.arms[0] = FairParts.part(this.items, "vogel_arm_l", level);
            this.arms[1] = FairParts.part(this.items, "vogel_arm_r", level);
            this.hands[0] = FairParts.part(this.items, "vogel_schwinge_l", level);
            this.hands[1] = FairParts.part(this.items, "vogel_schwinge_r", level);
        }
    }

    @Override
    public void extractRenderState(FlockEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        Level level = entity.level();
        this.load(level);
        state.birds.clear();
        Vec3 middle = new Vec3(state.x, state.y, state.z);
        if (entity.swarms()) {
            float t = entity.flies(partialTicks);
            for (int i = 0; i < FlockEntity.SWARM; i++) {
                float size = entity.size(i, t);
                if (size <= 0.01f) {
                    continue;
                }
                Vec3 at = entity.swarmed(i, t);
                Vec3 way = entity.swarmed(i, t + 0.5f).subtract(entity.swarmed(i, t - 0.5f));
                double along = Math.max(0.02, way.horizontalDistance());
                float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0f;
                float pitch = Mth.clamp((float) -(Mth.atan2(way.y, along) * Mth.RAD_TO_DEG), -55.0f, 55.0f);
                state.birds.add(new Shape(at.subtract(middle), yaw, pitch, Mth.sin(t * 0.3f + i * 1.9f) * 24.0f, t * 1.15f + i * 2.4f, 1.0f, false, size, light(level, at)));
            }
            return;
        }
        for (FlockEntity.Bird bird : entity.birds()) {
            Vec3 at = bird.was.lerp(bird.at, partialTicks);
            float yaw = Mth.rotLerp(partialTicks, bird.yawWas, bird.yaw);
            float roll = Mth.clamp(Mth.wrapDegrees(bird.yaw - bird.yawWas) * 2.6f, -38.0f, 38.0f);
            state.birds.add(new Shape(at.subtract(middle), yaw, Mth.lerp(partialTicks, bird.pitchWas, bird.pitch), roll, Mth.lerp(partialTicks, bird.flapWas, bird.flap), bird.beat, bird.sits, 1.0f, light(level, at)));
        }
    }

    private static int light(Level level, Vec3 at) {
        return LightCoordsUtil.getLightCoords(level, BlockPos.containing(at.x, at.y + 0.3, at.z));
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (this.body != null && this.sitting != null) {
            for (Shape bird : state.birds) {
                this.bird(bird, stack, collector, state.outlineColor);
            }
        }
        super.submit(state, stack, collector, camera);
    }

    private void bird(Shape bird, PoseStack stack, SubmitNodeCollector collector, int outline) {
        float p = 1.0f / 16.0f;
        float scale = SCALE * bird.size;
        stack.pushPose();
        stack.translate(bird.at.x, bird.at.y, bird.at.z);
        stack.rotate(Axis.YP.rotationDegrees(180.0f - bird.yaw));
        if (bird.sits) {
            stack.rotate(Axis.XP.rotationDegrees(-bird.pitch));
            stack.scale(scale, scale, scale);
            stack.translate(0.0f, 2.0f * p, 0.0f);                                             // (die Füße liegen im Modell bei y = 6, die Mitte bei 8)
            this.sitting.submit(stack, collector, bird.light, OverlayTexture.NO_OVERLAY, outline);
            stack.popPose();
            return;
        }
        float stroke = Mth.sin(bird.flap);
        stack.translate(0.0f, 0.25f - stroke * 0.05f * bird.beat, 0.0f);
        stack.rotate(Axis.XP.rotationDegrees(-bird.pitch));
        stack.rotate(Axis.ZP.rotationDegrees(bird.roll));
        stack.scale(scale, scale, scale);
        this.body.submit(stack, collector, bird.light, OverlayTexture.NO_OVERLAY, outline);
        float up = 10.0f + stroke * 46.0f * bird.beat;
        float fold = Mth.sin(bird.flap - 0.9f) * 34.0f * bird.beat - 4.0f;
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? 1.0f : -1.0f;
            stack.pushPose();
            stack.translate(side * SHOULDER_X * p, SHOULDER_Y * p, SHOULDER_Z * p);
            stack.rotate(Axis.ZP.rotationDegrees(side * up));
            this.arms[s].submit(stack, collector, bird.light, OverlayTexture.NO_OVERLAY, outline);
            stack.translate(side * ELBOW * p, 0.0f, 0.0f);
            stack.rotate(Axis.ZP.rotationDegrees(side * fold));
            this.hands[s].submit(stack, collector, bird.light, OverlayTexture.NO_OVERLAY, outline);
            stack.popPose();
        }
        stack.popPose();
    }
}
