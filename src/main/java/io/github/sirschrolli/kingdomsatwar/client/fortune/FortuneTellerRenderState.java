package io.github.sirschrolli.kingdomsatwar.client.fortune;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Zeichenzustand der Wahrsagerin: ihre Gestalt und wie weit sie die gezogene Karte gerade hochhält. */
public class FortuneTellerRenderState extends HumanoidRenderState {
    public int look;
    /** Die gezogene Karte hoch (0..1, weich). */
    public float reading;
}
