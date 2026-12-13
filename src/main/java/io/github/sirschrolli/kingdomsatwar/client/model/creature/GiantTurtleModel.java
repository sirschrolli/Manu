package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.GiantTurtleRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Die Riesenschildkröte (3.4.5): Im Wasser „fliegt“ sie mit den langen Vorderflossen – große, langsame Schläge auf und ab, die Spitzen
 * schwingen nach, die Hinterflossen steuern; an Land stemmt sie die Flossen in den Sand und schiebt sich abwechselnd vorwärts. Im
 * Panzer sind Kopf, Flossen und Schwanz eingezogen. Den Sattel zeigt sie nur gesattelt.
 */
public class GiantTurtleModel extends EntityModel<GiantTurtleRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart tail;
    private final ModelPart saddle;
    private final ModelPart leftFlipper;
    private final ModelPart leftTip;
    private final ModelPart rightFlipper;
    private final ModelPart rightTip;
    private final ModelPart leftRear;
    private final ModelPart rightRear;

    public GiantTurtleModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.tail = this.body.getChild("tail");
        this.saddle = this.body.getChild("saddle");
        this.leftFlipper = this.body.getChild("left_flipper");
        this.leftTip = this.leftFlipper.getChild("left_flipper_tip");
        this.rightFlipper = this.body.getChild("right_flipper");
        this.rightTip = this.rightFlipper.getChild("right_flipper_tip");
        this.leftRear = this.body.getChild("left_rear_flipper");
        this.rightRear = this.body.getChild("right_rear_flipper");
    }

    @Override
    public void setupAnim(GiantTurtleRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float swim = state.swimming;
        float land = 1.0f - swim;
        float hide = state.hiding;

        this.saddle.visible = state.saddled;

        // der Blick
        float out = 1.0f - hide;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * 0.6f * out;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.4f * out;

        // im Wasser: große, langsame Flossenschläge, die Spitzen schwingen nach, die Hinterflossen steuern
        if (swim > 0.0f) {
            float stroke = t * (0.09f + 0.16f * speed) + state.dash * 2.0f;
            float amp = (0.4f + 0.25f * speed + 0.5f * state.dash) * swim;
            float flap = Mth.sin(stroke);
            this.leftFlipper.zRot += flap * amp;
            this.rightFlipper.zRot -= flap * amp;
            this.leftFlipper.yRot += Mth.cos(stroke) * 0.22f * swim;
            this.rightFlipper.yRot -= Mth.cos(stroke) * 0.22f * swim;
            float lag = Mth.sin(stroke - 0.9f) * 0.35f * swim;
            this.leftTip.zRot += lag;
            this.rightTip.zRot -= lag;
            float paddle = Mth.sin(stroke * 0.5f) * 0.18f * swim;
            this.leftRear.yRot += paddle;
            this.rightRear.yRot -= paddle;
            this.head.y += Mth.sin(stroke + 1.2f) * 0.35f * swim;
            this.body.y += Mth.sin(stroke) * 0.4f * swim;
        }

        // an Land: die Flossen in den Sand gestemmt, abwechselnd schieben
        if (land > 0.0f) {
            float step = state.walkAnimationPos * 0.45f;
            float push = Mth.sin(step) * 0.5f * speed * land;
            this.leftFlipper.zRot += 0.32f * land;
            this.rightFlipper.zRot -= 0.32f * land;
            this.leftTip.zRot += 0.18f * land;
            this.rightTip.zRot -= 0.18f * land;
            this.leftFlipper.yRot += push;
            this.rightFlipper.yRot += push;
            this.leftRear.yRot -= push * 0.6f;
            this.rightRear.yRot -= push * 0.6f;
            this.leftRear.zRot += 0.2f * land;
            this.rightRear.zRot -= 0.2f * land;
            this.body.y -= Math.abs(Mth.sin(step)) * 0.9f * speed * land;
            // ruhig atmen
            this.head.y += Mth.sin(t * 0.05f) * 0.2f * land;
        }

        // Schwanz und Kiefer
        this.tail.yRot += Mth.sin(t * 0.08f) * 0.15f * out;
        this.jaw.xRot += Math.max(0.0f, Mth.sin(t * 0.03f) - 0.9f) * 2.5f * out;

        // in den Panzer: Kopf zurück, Flossen und Schwanz eingezogen
        if (hide > 0.0f) {
            this.head.z += 8.0f * hide;
            this.head.y += 1.0f * hide;
            float small = 1.0f - 0.45f * hide;
            this.head.xScale = this.head.yScale = this.head.zScale = 1.0f - 0.2f * hide;
            this.leftFlipper.yRot += 0.75f * hide;
            this.rightFlipper.yRot -= 0.75f * hide;
            this.leftFlipper.xScale = this.leftFlipper.yScale = this.leftFlipper.zScale = small;
            this.rightFlipper.xScale = this.rightFlipper.yScale = this.rightFlipper.zScale = small;
            this.leftRear.xScale = this.leftRear.yScale = this.leftRear.zScale = small;
            this.rightRear.xScale = this.rightRear.yScale = this.rightRear.zScale = small;
            this.leftRear.yRot -= 0.5f * hide;
            this.rightRear.yRot += 0.5f * hide;
            this.tail.zScale = this.tail.xScale = this.tail.yScale = 1.0f - 0.6f * hide;
            this.tail.z -= 3.0f * hide;
        }
    }
}
