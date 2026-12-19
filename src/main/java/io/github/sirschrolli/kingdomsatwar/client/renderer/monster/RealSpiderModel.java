package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Die naturgetreue Spinne (seit 1.0 Beta 2): Spinne, Höhlenspinne und Brutmutter. Die Bewegungen kommen aus {@link SpiderRig} –
 * der Wechselschritt der Vierergruppen, Ruhe mit tastenden Tastern, Drohen, Biss, Sprung, Klettern und das Einkrümmen im Tod.
 */
public class RealSpiderModel extends EntityModel<SpiderRenderState> {
    private final SpiderRig rig;
    private final float cadence;

    /** @param cadence Schrittfrequenz (kleine, langbeinige Arten trippeln schneller) */
    public RealSpiderModel(ModelPart root, float cadence) {
        super(root);
        this.rig = new SpiderRig(root);
        this.cadence = cadence;
    }

    @Override
    public void setupAnim(SpiderRenderState state) {
        super.setupAnim(state);
        float speed = Math.min(1.0f, state.walkAnimationSpeed * 1.5f);
        this.rig.walk(state.walkAnimationPos, speed, this.cadence, 0.42f, 0.5f);
        this.rig.idle(state.ageInTicks, state.seed, 1.0f - speed);
        this.rig.threat(state.threat);
        this.rig.bite(state.bite);
        this.rig.leap(state.airborne);
        this.rig.climb(state.climb);
        if (state.deathTime > 0.0f) {
            this.rig.curl(Math.min(1.0f, state.deathTime / 10.0f));
        }
    }
}
