package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastState;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.UrkriecherEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Der Urkriecher (2.0): ein wandelnder Hügel mit Bäumchen, Moos und Lampensamen; im Schlaf sieht man nur noch die Kuppe. */
public class UrkriecherRenderer extends BeastRenderer<UrkriecherEntity, BeastState> {
    public UrkriecherRenderer(EntityRendererProvider.Context context) {
        super(context, new BeastState(), 1.9f);
    }

    @Override
    public BeastState createRenderState() {
        return new BeastState();
    }

    @Override
    protected BeastShape shape(UrkriecherEntity mob) {
        return BeastShape.of("kriecher_riese");
    }

    @Override
    protected void animate(UrkriecherEntity mob, BeastState state, BeastAnimator.Input in, float partialTicks) {
        UrkriecherEntity.Act act = mob.act();
        in.act = act.clip;
        in.since = mob.actTime(partialTicks);
        in.stares = act != UrkriecherEntity.Act.NONE;
        in.runAt = 0.17f;
    }

    /** Krone und Ranken ragen über seinen Kasten hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(UrkriecherEntity mob, float partialTicks) {
        return super.getBoundingBoxForCulling(mob, partialTicks).inflate(1.6, 1.4, 1.6);
    }
}
