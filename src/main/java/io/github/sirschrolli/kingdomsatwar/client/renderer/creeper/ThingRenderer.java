package io.github.sirschrolli.kingdomsatwar.client.renderer.creeper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastView;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** Zeichnet, was Kriecher werfen und zurücklassen (seit 2.0): alles aus denselben kleinen Vierecken geformt wie sie selbst. */
public abstract class ThingRenderer<T extends Entity> extends EntityRenderer<T, ThingState> {
    protected final BeastModels<ThingState> models = new BeastModels<>(state -> state.pose);

    protected ThingRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** Welche Gestalt, welche Bewegung, wie groß. */
    protected abstract void show(T thing, ThingState state, float age, float partialTicks);

    @Override
    public ThingState createRenderState() {
        return new ThingState();
    }

    @Override
    public void extractRenderState(T thing, ThingState state, float partialTicks) {
        super.extractRenderState(thing, state, partialTicks);
        state.yaw = Mth.rotLerp(partialTicks, thing.yRotO, thing.getYRot());
        state.pitch = 0.0f;
        state.size = 1.0f;
        state.lift = 0.0f;
        this.show(thing, state, thing.tickCount + partialTicks, partialTicks);
        state.pose.cull = BeastView.culls();
    }

    /** Beginnt eine neue Haltung dieser Gestalt. */
    protected static BeastPose pose(String shape) {
        return new BeastPose(BeastShape.of(shape));
    }

    @Override
    public void submit(ThingState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        state.pose.detail(state.distanceToCameraSq, state.size);
        poses.pushPose();
        poses.translate(0.0f, state.lift, 0.0f);
        this.draw(state, poses, collector, state.yaw, state.pitch, state.size);
        poses.popPose();
        super.submit(state, poses, collector, camera);
    }

    /** Zeichnet die Haltung an dem Ort, an dem {@code poses} gerade steht. */
    protected void draw(ThingState state, PoseStack poses, SubmitNodeCollector collector, float yaw, float pitch, float size) {
        poses.rotate(Axis.YP.rotationDegrees(180.0f - yaw));
        poses.scale(-size, -size, size);
        if (pitch != 0.0f) {
            poses.rotate(Axis.XP.rotationDegrees(-pitch));
        }
        poses.translate(0.0f, -1.501f, 0.0f);
        this.models.submit(state, poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, -1);
    }

    @Override
    protected AABB getBoundingBoxForCulling(T thing, float partialTicks) {
        return super.getBoundingBoxForCulling(thing, partialTicks).inflate(1.0);
    }
}
