package io.github.sirschrolli.kingdomsatwar.client.renderer.creeper;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** Etwas Geformtes, das kein Lebewesen ist, für das Bild: seine Haltung, wohin es zeigt, wie groß es ist. */
public class ThingState extends EntityRenderState {
    public BeastPose pose = new BeastPose(BeastShape.of("samen"));
    /** Wohin seine Vorderseite zeigt (Grad, wie bei Lebewesen), und wie steil nach oben. */
    public float yaw;
    public float pitch;
    public float size = 1.0f;
    /** So hoch (Blöcke) über dem Ort des Wesens liegt sein Boden. */
    public float lift;
}
