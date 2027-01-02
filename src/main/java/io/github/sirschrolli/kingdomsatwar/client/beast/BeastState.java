package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Ein geformtes Wesen für das Bild: die Haltung dieses Augenblicks. */
public class BeastState extends LivingEntityRenderState {
    public BeastPose pose = new BeastPose(BeastShape.of("creeper_wald"));
    /** So viel größer als sein Modell wird es gezeichnet (der Riese ist ein gewöhnlicher Creeper, nur gewaltig). */
    public float size = 1.0f;
    /** Es ist zerplatzt, seine Teile fliegen. */
    public boolean burst;
}
