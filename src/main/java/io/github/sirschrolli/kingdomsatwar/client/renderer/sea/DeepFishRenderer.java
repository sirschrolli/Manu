package io.github.sirschrolli.kingdomsatwar.client.renderer.sea;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastState;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.DeepAct;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.DeepFishEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Tiefenschlinger und Blitzaal (seit 2.0): Der Leib neigt sich um seine Mitte, der Schwanz schlägt zur Seite und legt sich in der Kurve herum. */
public class DeepFishRenderer<T extends DeepFishEntity> extends BeastRenderer<T, DeepFishRenderer.State> {
    /** Ein Fisch für das Bild: seine Lage im Raum. */
    public static class State extends BeastState {
        public float pitch;
        public float roll;
        /** So hoch liegt die Mitte über den Füßen (Blöcke). */
        public float middle;
    }

    private final BeastShape shape;

    public DeepFishRenderer(EntityRendererProvider.Context context, String shape, float shadow) {
        super(context, example(shape), shadow);
        this.shape = BeastShape.of(shape);
    }

    private static State example(String shape) {
        State state = new State();
        state.pose = new BeastPose(BeastShape.of(shape));
        return state;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected BeastShape shape(T fish) {
        return this.shape;
    }

    @Override
    protected void animate(T fish, State state, BeastAnimator.Input in, float partialTicks) {
        state.pitch = fish.getXRot(partialTicks);
        state.roll = fish.roll(partialTicks);
        state.middle = fish.getBbHeight() * 0.5f;
        DeepAct act = fish.act();
        in.act = act.clip;
        in.since = fish.actTime(partialTicks);
        in.swims = true;
        in.beat = fish.beat(partialTicks);
        in.lookYaw = fish.bend(partialTicks);
        in.lookPitch = 0.0f;
        in.stares = true;
    }

    /** Erst die Richtung (wie jedes Wesen), dann Neigung und Lage um die Mitte des Leibs; die Gestalt ist um ihre eigene Mitte gebaut. */
    @Override
    protected void setupRotations(State state, PoseStack poses, float bodyRot, float entityScale) {
        super.setupRotations(state, poses, bodyRot, entityScale);
        poses.translate(0.0f, state.middle / Math.max(0.05f, entityScale), 0.0f);
        poses.rotateDegrees(Axis.XP, -state.pitch);
        poses.rotateDegrees(Axis.ZP, state.roll);
    }

    @Override
    protected AABB getBoundingBoxForCulling(T fish, float partialTicks) {
        return super.getBoundingBoxForCulling(fish, partialTicks).inflate(fish.length * 0.7 * fish.getScale());
    }
}
