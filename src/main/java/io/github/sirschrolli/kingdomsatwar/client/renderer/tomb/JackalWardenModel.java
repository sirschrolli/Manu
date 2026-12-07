package io.github.sirschrolli.kingdomsatwar.client.renderer.tomb;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Schakalwächter: schlafend steht er wie eine Statue, den Stab aufgestellt, den Kopf gesenkt. Wach schreitet er federnd, der Schurz
 * schwingt, die Ohren zucken. Der Hieb mit dem Sichelschwert von oben; zum Schattensprung duckt er sich und schnellt vor; beim
 * Skarabäenruf reckt er den Stab und heult; zur Waage des Gerichts breitet er die Arme wie Waagschalen und stößt den Stab in den Boden;
 * im Sandsturm dreht er sich mit ausgebreiteten Armen.
 */
public class JackalWardenModel extends EntityModel<TombBossRenderState> {
    private final ModelPart body;
    private final ModelPart kilt;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightLappet;
    private final ModelPart leftLappet;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart khopesh;
    private final ModelPart staff;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public JackalWardenModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.kilt = this.body.getChild("kilt");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.rightEar = this.head.getChild("right_ear");
        this.leftEar = this.head.getChild("left_ear");
        this.rightLappet = this.head.getChild("right_lappet");
        this.leftLappet = this.head.getChild("left_lappet");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.khopesh = this.rightArm.getChild("khopesh");
        this.staff = this.leftArm.getChild("staff");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ Gang und Atem
        float step = Mth.cos(pos * 0.66f);
        this.rightLeg.xRot += step * 1.0f * speed;
        this.leftLeg.xRot -= step * 1.0f * speed;
        this.rightArm.xRot -= step * 0.55f * speed;
        this.leftArm.xRot += step * 0.4f * speed;
        this.kilt.xRot += Math.abs(step) * 0.08f * speed;
        this.kilt.zRot += Mth.sin(pos * 0.66f) * 0.06f * speed;
        this.body.y += Math.abs(Mth.sin(pos * 0.66f)) * -0.6f * speed + Mth.sin(t * 0.07f) * 0.25f * wake;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * wake;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.7f * wake;
        // die Ohren zucken ab und zu
        float twitch = Mth.sin(t * 0.9f) > 0.96f ? 0.25f : 0.0f;
        this.rightEar.zRot += -twitch * wake;
        this.leftEar.zRot += Mth.sin(t * 0.85f + 1.0f) > 0.97f ? 0.25f * wake : 0.0f;
        this.rightLappet.xRot += -speed * 0.15f;
        this.leftLappet.xRot += -speed * 0.15f;
        this.jaw.xRot += Mth.sin(t * 0.05f) * 0.03f + (state.enraged ? 0.12f : 0.0f);

        // ------------------------------------------------------------ Schlaf: wie eine Statue, den Stab aufgestellt
        this.head.xRot += 0.35f * sleep;
        this.staff.xRot += 0.12f * sleep;
        this.leftArm.xRot += -0.35f * sleep;
        this.rightArm.xRot += -0.2f * sleep;
        this.khopesh.xRot += 0.9f * sleep;                                    // die Klinge gesenkt

        // ------------------------------------------------------------ der Hieb: von oben herab
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.65f) {
            float raise = Anim.bump(a, 0.15f, 0.2f, 0.3f);
            float cut = Anim.bump(a - 0.2f, 0.06f, 0.14f, 0.4f);
            this.rightArm.xRot += -2.4f * raise + 1.6f * cut;
            this.rightArm.zRot += 0.3f * raise;
            this.body.yRot += 0.25f * raise - 0.35f * cut;
            this.body.xRot += 0.15f * cut;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Schattensprung: ducken, dann vor (er verschwindet und steht im Rücken)
                float crouch = Anim.bump(s, 0.3f, 0.2f, 0.5f);
                float strike = Anim.bump(s - 0.5f, 0.06f, 0.15f, 0.35f);
                this.body.xRot += 0.45f * crouch + 0.2f * strike;
                this.rightLeg.xRot += -0.5f * crouch;
                this.leftLeg.xRot += 0.3f * crouch;
                this.rightArm.xRot += 0.6f * crouch - 2.0f * strike;
                this.leftArm.xRot += 0.8f * crouch;
                this.head.xRot += -0.3f * crouch;
            }
            case 2 -> {
                // Skarabäenruf: den Stab hoch, den Kopf in den Nacken – ein Heulen
                float up = Anim.bump(s, 0.3f, 0.8f, 1.2f);
                this.leftArm.xRot += -2.7f * up;
                this.leftArm.zRot += -0.2f * up;
                this.head.xRot += -0.7f * up;
                this.jaw.xRot += 0.5f * up;
                this.rightArm.zRot += 0.4f * up;
                this.body.xRot += -0.12f * up;
            }
            case 3 -> {
                // Waage des Gerichts: die Arme wie Waagschalen, dann der Stab in den Boden
                float weigh = Anim.bump(s, 0.3f, 0.55f, 0.95f);
                float slam = Anim.bump(s - 0.85f, 0.05f, 0.2f, 0.4f);
                float tilt = Mth.sin(t * 0.25f) * 0.25f * weigh;
                this.rightArm.zRot += 1.35f * weigh + tilt;
                this.leftArm.zRot += -1.35f * weigh + tilt;
                this.leftArm.xRot += -1.6f * slam;
                this.staff.xRot += 0.6f * slam;
                this.body.xRot += 0.25f * slam;
                this.head.xRot += 0.2f * slam - 0.15f * weigh;
            }
            case 4 -> {
                // Sandsturm: die Arme ausgebreitet, er dreht sich, dann ein Stoß
                float spread = Anim.bump(s, 0.25f, 1.1f, 1.5f);
                this.rightArm.zRot += 1.5f * spread;
                this.leftArm.zRot += -1.5f * spread;
                this.body.yRot += s * 9.0f * spread;
                this.kilt.xRot += 0.3f * spread;
                this.rightLappet.xRot += -0.6f * spread;
                this.leftLappet.xRot += -0.6f * spread;
            }
            default -> { }
        }
    }
}
