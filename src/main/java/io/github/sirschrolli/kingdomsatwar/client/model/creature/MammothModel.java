package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.MammothRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Das Mammut (3.4.4): stapft im Passgang daher – die schweren Säulenbeine diagonal im Takt, der Leib wiegt sich, der Rüssel pendelt, die
 * kleinen Ohren fächeln, der Schwanz schlägt. Zum Trompeten reckt es Kopf und Rüssel; zum Stampfen bäumt es sich vorn auf und kracht
 * herab; im Ansturm senkt es den Kopf, die Stoßzähne voran. Sattel und Packtaschen zeigt es nur, wenn es sie trägt; die Kälber haben
 * noch keine Stoßzähne.
 */
public class MammothModel extends EntityModel<MammothRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart earL;
    private final ModelPart earR;
    private final ModelPart trunk;
    private final ModelPart trunkMid;
    private final ModelPart trunkTip;
    private final ModelPart tuskL;
    private final ModelPart tuskR;
    private final ModelPart tail;
    private final ModelPart saddle;
    private final ModelPart bags;
    private final ModelPart leftFront;
    private final ModelPart rightFront;
    private final ModelPart leftHind;
    private final ModelPart rightHind;

    public MammothModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.earL = this.head.getChild("ear_l");
        this.earR = this.head.getChild("ear_r");
        this.trunk = this.head.getChild("trunk");
        this.trunkMid = this.trunk.getChild("trunk_mid");
        this.trunkTip = this.trunkMid.getChild("trunk_tip");
        this.tuskL = this.head.getChild("tusk_l");
        this.tuskR = this.head.getChild("tusk_r");
        this.tail = this.body.getChild("tail");
        this.saddle = this.body.getChild("saddle");
        this.bags = this.body.getChild("bags");
        this.leftFront = root.getChild("left_front_leg");
        this.rightFront = root.getChild("right_front_leg");
        this.leftHind = root.getChild("left_hind_leg");
        this.rightHind = root.getChild("right_hind_leg");
    }

    @Override
    public void setupAnim(MammothRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float pos = state.walkAnimationPos;

        this.saddle.visible = state.saddled;
        this.bags.visible = state.chested;
        this.tuskL.visible = !state.isBaby;
        this.tuskR.visible = !state.isBaby;

        // der Blick (der schwere Kopf dreht sich nur ein wenig)
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.5f;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.4f;

        // schwer stapfen: die Beine diagonal im Takt, der Leib wiegt sich und hebt sich mit jedem Schritt
        float step = pos * 0.5f;
        float swing = Mth.cos(step) * 0.45f * speed;
        this.leftFront.xRot += swing;
        this.rightHind.xRot += swing;
        this.rightFront.xRot -= swing;
        this.leftHind.xRot -= swing;
        this.body.y -= Math.abs(Mth.sin(step)) * 0.8f * speed;
        this.body.zRot += Mth.sin(step) * 0.035f * speed;
        this.head.xRot += Mth.sin(step * 2.0f) * 0.04f * speed;

        // der Rüssel pendelt (beim Gehen im Schritt), die Ohren fächeln, der Schwanz schlägt
        float sway = Mth.sin(t * 0.055f) * 0.07f + Mth.sin(step) * 0.12f * speed;
        this.trunk.xRot += sway;
        this.trunk.zRot += Mth.sin(t * 0.043f) * 0.06f + Mth.cos(step) * 0.08f * speed;
        this.trunkMid.xRot += Mth.sin(t * 0.055f - 0.6f) * 0.08f + sway * 0.4f;
        this.trunkTip.xRot += Mth.sin(t * 0.055f - 1.2f) * 0.12f;
        this.earL.yRot += Mth.sin(t * 0.09f) * 0.12f - 0.05f;
        this.earR.yRot -= Mth.sin(t * 0.09f + 0.7f) * 0.12f - 0.05f;
        this.tail.zRot += Mth.sin(t * 0.13f) * 0.18f;
        this.tail.xRot += Mth.sin(step) * 0.1f * speed;

        // grasen: den Kopf nieder, den Rüssel ins Futter
        float eat = state.eat;
        if (eat > 0.0f) {
            this.head.xRot += 0.75f * eat;
            this.trunk.xRot -= 0.35f * eat;
            this.trunkTip.xRot -= 0.6f * eat;
        }

        // im Ansturm: den Kopf gesenkt, die Stoßzähne voran, der Rüssel eingerollt
        float charge = state.charge;
        if (charge > 0.0f) {
            this.head.xRot += 0.32f * charge;
            this.trunk.xRot += 0.45f * charge;
            this.trunkMid.xRot += 0.35f * charge;
            this.trunkTip.xRot -= 0.4f * charge;
            this.body.xRot += 0.05f * charge;
            this.earL.yRot -= 0.35f * charge;
            this.earR.yRot += 0.35f * charge;
        }

        this.trumpet(state, t);
        this.stomp(state, t);
    }

    /** Trompeten: Kopf hoch, der Rüssel hoch in die Luft gereckt, die Ohren gespreizt. */
    private void trumpet(MammothRenderState state, float t) {
        float s = Anim.seconds(state.trumpet, t);
        if (s < 0.0f || s >= 2.0f) {
            return;
        }
        float up = Anim.bump(s, 0.3f, 1.4f, 2.0f);
        this.head.xRot -= 0.35f * up;
        this.trunk.xRot -= 1.9f * up;
        this.trunkMid.xRot -= 0.7f * up;
        this.trunkTip.xRot -= 0.5f * up;
        this.trunk.zRot += Mth.sin(t * 0.9f) * 0.05f * up;
        this.earL.yRot -= 0.5f * up;
        this.earR.yRot += 0.5f * up;
    }

    /** Stampfen: vorn aufbäumen, die Vorderbeine hoch – und mit ganzem Gewicht herab. */
    private void stomp(MammothRenderState state, float t) {
        float s = Anim.seconds(state.stomp, t);
        if (s < 0.0f || s >= 0.9f) {
            return;
        }
        float rear = Anim.bump(s, 0.25f, 0.35f, 0.5f);
        float slam = Anim.bump(s - 0.42f, 0.05f, 0.12f, 0.45f);
        this.body.xRot -= 0.32f * rear - 0.06f * slam;
        this.body.y -= 2.5f * rear;
        this.leftFront.xRot -= 0.9f * rear;
        this.rightFront.xRot -= 0.75f * rear;
        this.leftFront.y -= 4.0f * rear;
        this.rightFront.y -= 4.0f * rear;
        this.head.xRot -= 0.2f * rear - 0.25f * slam;
        this.trunk.xRot -= 0.8f * rear;
    }
}
