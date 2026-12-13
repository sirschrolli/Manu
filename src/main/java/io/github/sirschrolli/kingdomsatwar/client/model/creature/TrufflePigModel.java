package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.TrufflePigRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Das Trüffelschwein (3.4.7): ein Trab im Diagonalschritt, der Ringelschwanz zuckt. Beim Schnüffeln hebt es den Rüssel und zuckt
 * damit hin und her, beim Wühlen geht der Kopf tief und der Rüssel bohrt sich in die Erde, beim Fund hüpft es vorn kurz hoch. Im
 * Sitzen knicken die Hinterbeine ein. Das Geschirr nur zahm.
 */
public class TrufflePigModel extends EntityModel<TrufflePigRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart snout;
    private final ModelPart earL;
    private final ModelPart earR;
    private final ModelPart tail;
    private final ModelPart harness;
    private final ModelPart leftFront;
    private final ModelPart rightFront;
    private final ModelPart leftHind;
    private final ModelPart rightHind;

    public TrufflePigModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.snout = this.head.getChild("snout");
        this.earL = this.head.getChild("ear_l");
        this.earR = this.head.getChild("ear_r");
        this.tail = this.body.getChild("tail");
        this.harness = this.body.getChild("harness");
        this.leftFront = root.getChild("left_front_leg");
        this.rightFront = root.getChild("right_front_leg");
        this.leftHind = root.getChild("left_hind_leg");
        this.rightHind = root.getChild("right_hind_leg");
    }

    @Override
    public void setupAnim(TrufflePigRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float pos = state.walkAnimationPos;
        this.harness.visible = state.tame;

        // laufen
        this.leftFront.xRot = Anim.leg(pos, speed, 0.0f, 1.2f);
        this.rightHind.xRot = Anim.leg(pos, speed, 0.0f, 1.2f);
        this.rightFront.xRot = Anim.leg(pos, speed, Mth.PI, 1.2f);
        this.leftHind.xRot = Anim.leg(pos, speed, Mth.PI, 1.2f);
        this.body.y -= Math.abs(Mth.sin(pos * 0.6662f)) * 0.4f * speed;

        // der Blick
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 35.0f) * Anim.DEG;

        // Ohren und Schwanz
        this.earL.zRot += Mth.sin(t * 0.1f) * 0.05f + speed * 0.1f;
        this.earR.zRot -= Mth.sin(t * 0.1f + 1.0f) * 0.05f + speed * 0.1f;
        this.tail.yRot += Mth.sin(t * 0.35f) * 0.3f;
        this.tail.zRot += Mth.cos(t * 0.35f) * 0.15f;

        // wühlen: Kopf tief, der Rüssel bohrt, die Vorderbeine gespreizt
        float dig = state.dig;
        if (dig > 0.0f) {
            this.head.xRot += 0.75f * dig;
            this.head.yRot += Mth.sin(t * 0.9f) * 0.22f * dig;
            this.snout.xRot += (0.25f + Mth.sin(t * 1.6f) * 0.15f) * dig;
            this.body.xRot += 0.12f * dig;
            this.body.y += 0.6f * dig;
            this.leftFront.zRot -= 0.12f * dig;
            this.rightFront.zRot += 0.12f * dig;
            this.tail.yRot += Mth.sin(t * 1.2f) * 0.4f * dig;
        }

        // sitzen: die Hinterbeine knicken ein, der Leib neigt sich nach hinten
        float sit = state.sit;
        if (sit > 0.0f) {
            this.body.xRot -= 0.42f * sit;
            this.body.y += 2.4f * sit;
            this.leftHind.xRot -= 1.45f * sit;
            this.rightHind.xRot -= 1.45f * sit;
            this.leftHind.y += 4.0f * sit;
            this.rightHind.y += 4.0f * sit;
            this.leftHind.z -= 1.5f * sit;
            this.rightHind.z -= 1.5f * sit;
            this.head.xRot += 0.25f * sit;
        }

        this.sniff(state, t);
        this.found(state, t);
    }

    /** Schnüffeln: der Rüssel hebt sich und zuckt hin und her, die Ohren stellen sich. */
    private void sniff(TrufflePigRenderState state, float t) {
        float s = Anim.seconds(state.sniff, t);
        if (s < 0.0f || s >= 1.6f) {
            return;
        }
        float up = Anim.bump(s, 0.2f, 1.2f, 1.6f);
        this.head.xRot -= 0.45f * up;
        this.head.yRot += Mth.sin(s * 9.0f) * 0.18f * up;
        this.snout.xRot -= (0.15f + Mth.sin(s * 28.0f) * 0.08f) * up;
        this.earL.xRot -= 0.3f * up;
        this.earR.xRot -= 0.3f * up;
    }

    /** Der Fund: vorn ein kleiner Freudensprung, der Rüssel hoch, der Schwanz wirbelt. */
    private void found(TrufflePigRenderState state, float t) {
        float s = Anim.seconds(state.found, t);
        if (s < 0.0f || s >= 1.0f) {
            return;
        }
        float hop = Anim.bump(s, 0.15f, 0.25f, 0.5f);
        this.body.xRot -= 0.25f * hop;
        this.body.y -= 1.5f * hop;
        this.leftFront.xRot -= 0.6f * hop;
        this.rightFront.xRot -= 0.6f * hop;
        this.leftFront.y -= 1.5f * hop;
        this.rightFront.y -= 1.5f * hop;
        float joy = Anim.bump(s, 0.1f, 0.7f, 1.0f);
        this.head.xRot -= 0.5f * joy;
        this.tail.yRot += Mth.sin(t * 2.0f) * 0.6f * joy;
    }
}
