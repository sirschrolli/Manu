package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/**
 * Der Moosling (Arachnophobie-Modus): der Moosball dreht sich, wohin er schaut, hüpft und watschelt beim Laufen auf seinen
 * Stummelfüßen und atmet im Stehen. Obenauf trägt jede Art ihr Zeichen (Blattschopf, Krone, Strickmütze, Kristalle oder den
 * kleinen Ritter) – {@link #show} blendet das passende ein.
 */
public class MooslingModel extends EntityModel<LivingEntityRenderState> {
    /** Die Zusatzteile oben auf dem Ball (Knochen am Kopf). */
    private static final String[] EXTRAS = {"sprout", "crown", "knit_cap", "crystals", "rider"};
    private final ModelPart head;
    private final ModelPart front;
    private final ModelPart back;

    public MooslingModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        this.front = root.getChild("body0");
        this.back = root.getChild("body1");
    }

    /** Nur dieses Zusatzteil zeigen (die übrigen ausblenden). */
    public void show(String extra) {
        for (String name : EXTRAS) {
            if (this.head.hasChild(name)) {
                this.head.getChild(name).visible = name.equals(extra);
            }
        }
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        this.head.yRot = state.yRot * Mth.DEG_TO_RAD;
        this.head.xRot = state.xRot * Mth.DEG_TO_RAD;
        float speed = Math.min(1.0f, state.walkAnimationSpeed * 1.5f);
        float step = Mth.sin(state.walkAnimationPos * 0.9f);
        // laufend: hüpfen und watscheln, die Füße abwechselnd gehoben
        this.head.y -= Math.abs(step) * speed * 1.8f;
        this.head.zRot += step * speed * 0.12f;
        this.front.y -= Math.max(0.0f, step) * speed * 1.5f;
        this.back.y -= Math.max(0.0f, -step) * speed * 1.5f;
        // stehend: ruhig atmen
        float breath = Mth.sin(state.ageInTicks * 0.09f) * 0.025f * (1.0f - speed);
        this.head.xScale = 1.0f + breath;
        this.head.zScale = 1.0f + breath;
        this.head.yScale = 1.0f - breath;
        if (this.head.hasChild("sprout")) {
            this.head.getChild("sprout").zRot = Mth.sin(state.ageInTicks * 0.07f) * 0.08f + step * speed * 0.2f;
        }
    }
}
