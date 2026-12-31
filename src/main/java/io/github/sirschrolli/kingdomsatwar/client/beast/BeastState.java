package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Ein geformtes Wesen für das Bild: die Haltung dieses Augenblicks. */
public class BeastState extends LivingEntityRenderState {
    public BeastPose pose = new BeastPose(BeastShape.of("kriecher_wald"));
    /** Es ist zerplatzt, seine Teile fliegen. */
    public boolean burst;
}
