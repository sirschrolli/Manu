package io.github.sirschrolli.kingdomsatwar.client.renderer.sea;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastState;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleAct;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleKind;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Die Wale (seit 2.0): Der Leib dreht sich um seine Mitte – steil hinauf beim Sprung, auf die Seite beim Winken –, die Fluke schlägt so oft, wie sein Tempo es verlangt,
 * und in der Kurve legt sich der Schwanz herum.
 */
public class WhaleRenderer extends BeastRenderer<WhaleEntity, WhaleRenderer.State> {
    /** Ein Wal für das Bild: seine Lage im Raum. */
    public static class State extends BeastState {
        public float pitch;
        public float roll;
        /** So hoch liegt die Mitte über den Füßen (Blöcke). */
        public float middle;
    }

    private final BeastShape shape;

    public WhaleRenderer(EntityRendererProvider.Context context, WhaleKind kind) {
        super(context, example(kind), kind.width * 0.9f);
        this.shape = BeastShape.of("wal_" + kind.shape);
    }

    private static State example(WhaleKind kind) {
        State state = new State();
        state.pose = new io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose(BeastShape.of("wal_" + kind.shape));
        return state;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected BeastShape shape(WhaleEntity whale) {
        return this.shape;
    }

    @Override
    protected void animate(WhaleEntity whale, State state, BeastAnimator.Input in, float partialTicks) {
        state.pitch = whale.pitch(partialTicks);
        state.roll = whale.roll(partialTicks);
        state.middle = whale.getBbHeight() * 0.5f;
        WhaleAct act = whale.act();
        in.act = act.clip;
        in.since = whale.actTime(partialTicks);
        in.swims = act != WhaleAct.SING && act != WhaleAct.SPY;
        in.beat = whale.beat(partialTicks);
        in.lookYaw = whale.bend(partialTicks);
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
    protected AABB getBoundingBoxForCulling(WhaleEntity whale, float partialTicks) {
        return super.getBoundingBoxForCulling(whale, partialTicks).inflate(whale.kind.length * 0.6 * whale.getScale());
    }
}
