package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;

/** Ein Kriecher für das Bild: seine Art und die Haltung dieses Augenblicks. */
public class PlantCreeperRenderState extends CreeperRenderState {
    public int look;
    public BeastPose pose = new BeastPose(BeastShape.of("kriecher_wald"));
    /** Er ist zerplatzt, seine Teile fliegen. */
    public boolean burst;
}
