package io.github.sirschrolli.kingdomsatwar.client.fortune;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Die Wahrsagerin auf dem Menschen-Skelett: Sie steht still hinter ihrer Kugel und lässt die Hände darüber kreisen; nach einer Lesung
 * hält sie die gezogene Karte hoch. Die Enden ihres Kopftuchs und die Haare schwingen nach, das Münzband klimpert beim Gehen. Die
 * Beine schwingen unter dem langen Rock nur wenig.
 */
public class FortuneTellerModel extends HumanoidModel<FortuneTellerRenderState> {
    private final ModelPart tailLeft;
    private final ModelPart tailRight;
    private final ModelPart hair;
    private final ModelPart coins;

    public FortuneTellerModel(ModelPart root) {
        super(root);
        ModelPart knot = this.head.getChild("scarf").getChild("scarf_knot");
        this.tailLeft = knot.getChild("scarf_tail_l");
        this.tailRight = knot.getChild("scarf_tail_r");
        this.hair = this.head.getChild("long_hair");
        this.coins = this.head.getChild("coins");
    }

    @Override
    public void setupAnim(FortuneTellerRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float walk = Math.min(1.0f, state.walkAnimationSpeed * 2.5f);
        float step = Mth.sin(state.walkAnimationPos * 0.6662f) * state.walkAnimationSpeed;
        // unter dem langen Rock nur kleine Schritte; die Arme etwas vom Rock weg
        this.rightLeg.xRot *= 0.35f;
        this.leftLeg.xRot *= 0.35f;
        this.rightArm.zRot += 0.08f;
        this.leftArm.zRot -= 0.08f;
        // Haare und Tuchenden hängen, wie der Kopf sich neigt, und schwingen nach
        float pitch = Math.max(0.0f, this.head.xRot);
        this.hair.xRot = this.hair.getInitialPose().xRot() - pitch * 0.9f;
        float sway = Mth.sin(t * 0.07f) * 0.04f + step * 0.25f;
        this.tailLeft.xRot = this.tailLeft.getInitialPose().xRot() - pitch * 0.9f + Math.abs(step) * 0.2f;
        this.tailRight.xRot = this.tailRight.getInitialPose().xRot() - pitch * 0.9f + Math.abs(step) * 0.2f;
        this.tailLeft.zRot = this.tailLeft.getInitialPose().zRot() + sway;
        this.tailRight.zRot = this.tailRight.getInitialPose().zRot() + sway * 0.8f;
        this.coins.xRot = Mth.sin(state.walkAnimationPos * 1.3f) * state.walkAnimationSpeed * 0.25f;
        // im Stehen kreisen die Hände über der Kugel
        float idle = (1.0f - walk) * (1.0f - state.reading);
        if (idle > 0.001f) {
            float c = t * 0.08f;
            this.rightArm.xRot = Mth.lerp(idle, this.rightArm.xRot, -0.78f + Mth.sin(c) * 0.07f);
            this.rightArm.yRot = Mth.lerp(idle, this.rightArm.yRot, -0.38f + Mth.cos(c) * 0.09f);
            this.leftArm.xRot = Mth.lerp(idle, this.leftArm.xRot, -0.78f + Mth.sin(c + Mth.PI) * 0.07f);
            this.leftArm.yRot = Mth.lerp(idle, this.leftArm.yRot, 0.38f + Mth.cos(c + Mth.PI) * 0.09f);
        }
        // nach der Lesung: die Karte hoch, die andere Hand weist auf sie
        float r = state.reading;
        if (r > 0.001f) {
            this.rightArm.xRot = Mth.lerp(r, this.rightArm.xRot, -1.5f + Mth.sin(t * 0.15f) * 0.04f);
            this.rightArm.yRot = Mth.lerp(r, this.rightArm.yRot, -0.18f);
            this.rightArm.zRot = Mth.lerp(r, this.rightArm.zRot, 0.0f);
            this.leftArm.xRot = Mth.lerp(r, this.leftArm.xRot, -1.05f);
            this.leftArm.yRot = Mth.lerp(r, this.leftArm.yRot, 0.5f);
        }
    }
}
