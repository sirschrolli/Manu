package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CreatureRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Die Mimik (3.4.1) – was in der Truhe steckt: Der Deckel mit Gaumen, Zähnen und Augen öffnet sich genau wie der Deckel der Truhe
 * (die zeichnet MimicRenderer darüber), die Beine wachsen beim Erwachen aus dem Boden der Truhe und heben sie an, und wenn sie rennt,
 * trippeln sie im Kreuzgang, die Truhe wippt und schaukelt, die Zunge hängt heraus und schlackert. Als Truhe ist von alldem nichts zu
 * sehen (es wird gar nicht erst gezeichnet: bis 1.1.3 schimmerten die vorderen Zähne durch das Holz) – nur wenn sie den Deckel einen Spalt
 * hebt, schaut die Zungenspitze vorn heraus.
 */
public class MimicModel extends EntityModel<CreatureRenderState> {
    /** Weiter offen als dieser Spalt (den hebt sie als Truhe manchmal, 0,08), und man sieht die Zähne. */
    private static final float GAP = 0.12f;
    private final ModelPart body;
    private final ModelPart teeth;
    private final ModelPart lid;
    private final ModelPart lidTeeth;
    private final ModelPart tongue;
    private final ModelPart tongueMid;
    private final ModelPart tongueTip;
    /** Beine: vorn links, vorn rechts, hinten links, hinten rechts. */
    private final ModelPart[] legs = new ModelPart[4];

    public MimicModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.teeth = this.body.getChild("teeth");
        this.lid = this.body.getChild("lid");
        this.lidTeeth = this.lid.getChild("lid_teeth");
        this.tongue = this.body.getChild("tongue");
        this.tongueMid = this.tongue.getChild("tongue_mid");
        this.tongueTip = this.tongueMid.getChild("tongue_tip");
        this.legs[0] = this.body.getChild("left_front_leg");
        this.legs[1] = this.body.getChild("right_front_leg");
        this.legs[2] = this.body.getChild("left_hind_leg");
        this.legs[3] = this.body.getChild("right_hind_leg");
    }

    /** Der Leib, in dem die Truhe sitzt (MimicRenderer zeichnet die Truhe in seiner Lage). */
    public ModelPart body() {
        return this.body;
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float out = state.legs;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f) * out;
        float phase = state.walkAnimationPos * 0.9f;

        // auf den Beinen: die Truhe hebt sich, wippt beim Rennen und schaukelt hin und her
        this.body.y = -Mimic.LIFT * out - Math.abs(Mth.sin(phase)) * 0.9f * speed;
        this.body.zRot = Mth.sin(phase) * 0.07f * speed;
        this.body.xRot = -0.05f * speed;

        // der Deckel – genau wie bei der Truhe
        this.lid.xRot = -state.lid * Mth.HALF_PI;

        // eine Truhe mit geschlossenem Deckel ist nichts als eine Truhe; durch den Spalt sieht man keine Zähne
        this.body.visible = state.lid > 0.005f || out > 0.03f;
        this.teeth.visible = this.lidTeeth.visible = !state.disguised || state.lid > GAP;

        // die Beine: aus dem Boden gewachsen (nach ihrer Länge gestreckt), im Kreuzgang
        boolean shown = out > 0.03f;
        float swing = Mth.sin(phase) * 0.85f * speed;
        for (int i = 0; i < this.legs.length; i++) {
            ModelPart leg = this.legs[i];
            leg.visible = shown;
            leg.yScale = Math.max(0.01f, out);
            leg.xRot = (i == 0 || i == 3) ? swing : -swing;
        }

        // die Zunge: nur bei offenem Deckel; hängt heraus und schlackert (beim Biss zieht sie sie ein)
        boolean tongue = state.lid > 0.04f;
        this.tongue.visible = tongue;
        if (tongue && !state.disguised) {
            float wag = Mth.sin(t * 0.32f) * 0.22f + Mth.sin(phase) * 0.2f * speed;
            float bite = Math.max(0.0f, state.lid - 0.9f) * 3.0f;
            this.tongue.xRot = -0.12f - bite * 0.3f;
            this.tongue.z = -bite * 2.5f + 4.5f;
            this.tongueMid.xRot = 0.42f + Mth.sin(t * 0.21f) * 0.08f;
            this.tongueMid.yRot = wag;
            this.tongueTip.xRot = 0.55f + Mth.sin(t * 0.27f + 1.0f) * 0.12f;
            this.tongueTip.yRot = wag * 0.8f;
        }
    }
}
