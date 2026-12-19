package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Rußschwinge: schlägt unablässig mit den Flügeln (die Spitzen schwingen nach), die Ohren zucken, die Krallen hängen. Beim Biss reckt sie
 * den Kopf vor; im Sturzflug legt sie die Flügel an und stößt herab.
 */
public class SootWingModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightWing;
    private final ModelPart rightWingTip;
    private final ModelPart leftWing;
    private final ModelPart leftWingTip;
    private final ModelPart rightFoot;
    private final ModelPart leftFoot;
    private final ModelPart tail;

    public SootWingModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.rightEar = this.head.getChild("right_ear");
        this.leftEar = this.head.getChild("left_ear");
        this.rightWing = this.body.getChild("right_wing");
        this.rightWingTip = this.rightWing.getChild("right_wing_tip");
        this.leftWing = this.body.getChild("left_wing");
        this.leftWingTip = this.leftWing.getChild("left_wing_tip");
        this.rightFoot = this.body.getChild("right_foot");
        this.leftFoot = this.body.getChild("left_foot");
        this.tail = this.body.getChild("tail");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;

        // ------------------------------------------------------------ Flügelschlag
        float flap = Mth.sin(t * 0.55f);
        float lag = Mth.sin(t * 0.55f - 0.8f);
        this.rightWing.zRot += flap * 0.9f;
        this.leftWing.zRot -= flap * 0.9f;
        this.rightWingTip.zRot += lag * 0.7f;
        this.leftWingTip.zRot -= lag * 0.7f;
        this.body.y += -flap * 1.4f - 4.0f;
        this.body.xRot += 0.25f * state.drift + Mth.sin(t * 0.07f) * 0.04f;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * 0.9f;
        this.head.xRot += Mth.clamp(state.xRot, -40.0f, 40.0f) * Anim.DEG * 0.7f;
        this.rightEar.zRot += Mth.sin(t * 0.3f) * 0.08f;
        this.leftEar.zRot -= Mth.sin(t * 0.3f + 1.1f) * 0.08f;
        this.rightFoot.xRot += Mth.sin(t * 0.1f) * 0.1f;
        this.leftFoot.xRot += Mth.sin(t * 0.1f + 0.6f) * 0.1f;
        this.tail.xRot += lag * 0.2f;

        // ------------------------------------------------------------ Biss: der Kopf schnellt vor
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.4f) {
            float snap = Anim.bump(a, 0.08f, 0.14f, 0.3f);
            this.head.xRot += 0.4f * snap;
            this.head.z += -1.5f * snap;
        }

        // ------------------------------------------------------------ Sturzflug: Flügel angelegt, der Kopf voran
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.4f) {
            float fold = Anim.bump(b - 0.35f, 0.12f, 0.75f, 1.0f);
            this.rightWing.zRot += -flap * 0.9f * fold + 1.0f * fold;
            this.leftWing.zRot += flap * 0.9f * fold - 1.0f * fold;
            this.rightWing.yRot += -0.6f * fold;
            this.leftWing.yRot += 0.6f * fold;
            this.rightWingTip.zRot += 1.2f * fold;
            this.leftWingTip.zRot += -1.2f * fold;
            this.body.xRot += 0.6f * fold;
        }
    }
}
