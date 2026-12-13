package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.BloodhoundRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Bluthund (3.4.8): ein schwerer Trab im Diagonalschritt, die langen Ohren schwingen mit, die Rute pendelt (zahm wedelt sie). Auf
 * der Fährte geht die Nase tief zum Boden, der Hals streckt sich, die Rute steht hoch; beim Schnüffeln zuckt die Nase. Beim Geläut
 * hebt er den Kopf, das Maul geht auf. Im Sitzen knicken die Hinterbeine ein, der Leib richtet sich auf.
 */
public class BloodhoundModel extends EntityModel<BloodhoundRenderState> {
    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart earL;
    private final ModelPart earR;
    private final ModelPart collar;
    private final ModelPart tail;
    private final ModelPart tailTip;
    private final ModelPart leftFront;
    private final ModelPart rightFront;
    private final ModelPart leftHind;
    private final ModelPart rightHind;

    public BloodhoundModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.neck = this.body.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.earL = this.head.getChild("ear_l");
        this.earR = this.head.getChild("ear_r");
        this.collar = this.neck.getChild("collar");
        this.tail = this.body.getChild("tail");
        this.tailTip = this.tail.getChild("tail_tip");
        this.leftFront = root.getChild("left_front_leg");
        this.rightFront = root.getChild("right_front_leg");
        this.leftHind = root.getChild("left_hind_leg");
        this.rightHind = root.getChild("right_hind_leg");
    }

    @Override
    public void setupAnim(BloodhoundRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float pos = state.walkAnimationPos;
        this.collar.visible = state.tame;

        // laufen: schwerer Trab, der Leib wiegt, die Ohren schwingen
        this.leftFront.xRot = Anim.leg(pos, speed, 0.0f, 1.1f);
        this.rightHind.xRot = Anim.leg(pos, speed, 0.0f, 1.1f);
        this.rightFront.xRot = Anim.leg(pos, speed, Mth.PI, 1.1f);
        this.leftHind.xRot = Anim.leg(pos, speed, Mth.PI, 1.1f);
        this.body.y -= Math.abs(Mth.sin(pos * 0.6662f)) * 0.5f * speed;
        this.body.zRot += Mth.sin(pos * 0.6662f) * 0.03f * speed;
        float swing = Mth.sin(pos * 0.6662f) * 0.25f * speed;
        this.earL.xRot += swing;
        this.earR.xRot -= swing;
        this.earL.zRot -= Math.abs(swing) * 0.4f;
        this.earR.zRot += Math.abs(swing) * 0.4f;

        // der Blick (Hals und Kopf teilen sich die Drehung)
        float yaw = Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG;
        float pitch = Mth.clamp(state.xRot, -30.0f, 40.0f) * Anim.DEG;
        this.neck.yRot += yaw * 0.4f;
        this.head.yRot += yaw * 0.6f;
        this.head.xRot += pitch;

        // die Rute: zahm wedelt sie, wild pendelt sie langsam
        float wag = state.tame ? Mth.sin(t * 0.55f) * 0.45f : Mth.sin(t * 0.12f) * 0.12f;
        this.tail.yRot += wag;
        this.tailTip.yRot += wag * 0.6f;

        // auf der Fährte: der Hals streckt sich nach vorn unten, die Nase am Boden, die Rute hoch
        float trail = state.trail;
        if (trail > 0.0f) {
            this.neck.xRot += 0.55f * trail;
            this.head.xRot += 0.45f * trail;
            this.head.yRot += Mth.sin(t * 0.25f) * 0.18f * trail;
            this.tail.xRot -= 0.25f * trail;
            this.earL.xRot -= 0.3f * trail;
            this.earR.xRot -= 0.3f * trail;
        }

        // im Angriff: Kopf vor, Rute steif
        float angry = state.angry;
        if (angry > 0.0f) {
            this.neck.xRot += 0.2f * angry;
            this.head.xRot -= 0.15f * angry;
            this.jaw.xRot += 0.3f * angry * (0.6f + 0.4f * Mth.sin(t * 0.5f));
            this.tail.xRot += 0.2f * angry;
        }

        // sitzen: die Hinterbeine knicken ein, der Leib richtet sich vorn auf
        float sit = state.sit;
        if (sit > 0.0f) {
            this.body.xRot -= 0.55f * sit;
            this.body.y += 2.6f * sit;
            this.body.z += 0.8f * sit;
            this.neck.xRot += 0.3f * sit;
            this.leftHind.xRot -= 1.45f * sit;
            this.rightHind.xRot -= 1.45f * sit;
            this.leftHind.y += 6.0f * sit;
            this.rightHind.y += 6.0f * sit;
            this.leftHind.z -= 0.4f * sit;
            this.rightHind.z -= 0.4f * sit;
            this.leftFront.z -= 0.6f * sit;
            this.rightFront.z -= 0.6f * sit;
            this.tail.xRot += 0.9f * sit;
        }

        this.sniff(state, t);
        this.bay(state, t);
    }

    /** Schnüffeln: die Nase zuckt, der Kopf geht ein wenig vor und zurück. */
    private void sniff(BloodhoundRenderState state, float t) {
        float s = Anim.seconds(state.sniff, t);
        if (s < 0.0f || s >= 1.4f) {
            return;
        }
        float k = Anim.bump(s, 0.15f, 1.1f, 1.4f);
        this.head.xRot += (0.12f + Mth.sin(s * 30.0f) * 0.06f) * k;
        this.neck.xRot += 0.1f * k;
        this.jaw.xRot += Math.max(0.0f, Mth.sin(s * 30.0f)) * 0.05f * k;
    }

    /** Das Geläut: der Kopf hoch, das Maul weit auf, die Ohren fallen zurück. */
    private void bay(BloodhoundRenderState state, float t) {
        float s = Anim.seconds(state.bay, t);
        if (s < 0.0f || s >= 2.4f) {
            return;
        }
        float k = Anim.bump(s, 0.3f, 1.9f, 2.4f);
        this.neck.xRot -= 0.55f * k;
        this.head.xRot -= 0.45f * k;
        this.jaw.xRot += (0.55f + Mth.sin(s * 6.0f) * 0.08f) * k;
        this.earL.xRot += 0.35f * k;
        this.earR.xRot += 0.35f * k;
        this.tail.xRot -= 0.2f * k;
    }
}
