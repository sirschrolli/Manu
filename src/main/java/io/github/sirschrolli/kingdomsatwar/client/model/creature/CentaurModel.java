package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CentaurRenderState;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Der Zentaur (3.4.6): im Schritt diagonal (die Knie beugen sich beim Vorschwingen), im Galopp schwingen die Beine paarweise, der
 * Leib wiegt sich, der Schweif hebt sich. Der Mensch dreht sich in der Hüfte nach dem, was er ansieht; im Anschlag hebt er beide
 * Arme, die Zughand an der Sehne. Beim Treten bäumt sich das Pferd auf (Drehpunkt über der Hinterhand) und schlägt mit den
 * Vorderhufen; der Mensch bleibt aufrecht.
 */
public class CentaurModel extends EntityModel<CentaurRenderState> implements ArmedModel<CentaurRenderState> {
    private final ModelPart body;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart ponytail;
    private final ModelPart ponytailTip;
    private final ModelPart braidL;
    private final ModelPart braidR;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart tail;
    private final ModelPart tailHair;
    private final ModelPart tailEnd;
    private final ModelPart leftFront;
    private final ModelPart rightFront;
    private final ModelPart leftHind;
    private final ModelPart rightHind;
    private final ModelPart leftFrontShin;
    private final ModelPart rightFrontShin;
    private final ModelPart leftHindShin;
    private final ModelPart rightHindShin;

    public CentaurModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.torso = this.body.getChild("torso");
        this.head = this.torso.getChild("head");
        this.ponytail = this.head.getChild("ponytail");
        this.ponytailTip = this.ponytail.getChild("ponytail_tip");
        this.braidL = this.head.getChild("braid_l");
        this.braidR = this.head.getChild("braid_r");
        this.leftArm = this.torso.getChild("left_arm");
        this.rightArm = this.torso.getChild("right_arm");
        this.tail = this.body.getChild("tail");
        this.tailHair = this.tail.getChild("tail_hair");
        this.tailEnd = this.tailHair.getChild("tail_end");
        this.leftFront = this.body.getChild("left_front_leg");
        this.rightFront = this.body.getChild("right_front_leg");
        this.leftHind = this.body.getChild("left_hind_leg");
        this.rightHind = this.body.getChild("right_hind_leg");
        this.leftFrontShin = this.leftFront.getChild("left_front_shin");
        this.rightFrontShin = this.rightFront.getChild("right_front_shin");
        this.leftHindShin = this.leftHind.getChild("left_hind_shin");
        this.rightHindShin = this.rightHind.getChild("right_hind_shin");
    }

    @Override
    public void setupAnim(CentaurRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float gallop = state.gallop;
        float walk = 1.0f - gallop;
        float pos = state.walkAnimationPos;

        // ---- die Beine: Schritt (diagonal) und Galopp (paarweise, vorn und hinten versetzt)
        float c = pos * 0.6662f;
        float g = pos * 0.45f;
        float lf = Mth.cos(c) * walk + Mth.cos(g) * gallop;
        float rf = Mth.cos(c + Mth.PI) * walk + Mth.cos(g + 0.45f) * gallop;
        float lh = Mth.cos(c + Mth.PI) * walk + Mth.cos(g + Mth.PI + 0.25f) * gallop;
        float rh = Mth.cos(c) * walk + Mth.cos(g + Mth.PI + 0.7f) * gallop;
        float amp = (0.75f * walk + 1.05f * gallop) * speed;
        this.leftFront.xRot += lf * amp;
        this.rightFront.xRot += rf * amp;
        this.leftHind.xRot += lh * amp;
        this.rightHind.xRot += rh * amp;
        // die Knie beugen sich, während das Bein nach vorn schwingt
        float lfs = Mth.sin(c) * walk + Mth.sin(g) * gallop;
        float rfs = Mth.sin(c + Mth.PI) * walk + Mth.sin(g + 0.45f) * gallop;
        float lhs = Mth.sin(c + Mth.PI) * walk + Mth.sin(g + Mth.PI + 0.25f) * gallop;
        float rhs = Mth.sin(c) * walk + Mth.sin(g + Mth.PI + 0.7f) * gallop;
        float bend = (0.9f + 0.5f * gallop) * speed;
        this.leftFrontShin.xRot += Math.max(0.0f, lfs) * bend;
        this.rightFrontShin.xRot += Math.max(0.0f, rfs) * bend;
        this.leftHindShin.xRot -= Math.max(0.0f, lhs) * bend * 0.7f;
        this.rightHindShin.xRot -= Math.max(0.0f, rhs) * bend * 0.7f;

        // ---- der Leib: im Schritt ein leichtes Auf und Ab, im Galopp ein Wiegen
        float rock = Mth.sin(g + 0.6f) * 0.07f * gallop * speed;
        this.body.y -= Math.abs(Mth.sin(c)) * 0.5f * walk * speed + Math.max(0.0f, Mth.sin(g)) * 1.2f * gallop * speed;
        this.body.xRot += rock;

        // ---- der Schweif pendelt; im Galopp hebt er sich
        float swish = Mth.sin(t * 0.11f);
        this.tail.yRot += swish * 0.12f + Mth.sin(c) * 0.08f * speed * walk;
        this.tail.xRot -= 0.35f * gallop * speed;
        this.tailHair.yRot += Mth.sin(t * 0.11f - 0.8f) * 0.1f;
        this.tailHair.xRot -= 0.2f * gallop * speed;
        this.tailEnd.yRot += Mth.sin(t * 0.11f - 1.6f) * 0.12f;
        this.tailEnd.xRot -= 0.15f * gallop * speed + Mth.sin(g) * 0.12f * gallop * speed;

        // ---- der Mensch: dreht sich in der Hüfte, im Galopp leicht vorgebeugt, bleibt beim Wiegen aufrecht
        float yaw = Mth.clamp(state.yRot, -105.0f, 105.0f) * Anim.DEG;
        float pitch = Mth.clamp(state.xRot, -45.0f, 45.0f) * Anim.DEG;
        float hip = yaw * 0.55f;
        this.torso.yRot += hip;
        this.torso.xRot += 0.12f * gallop * speed - rock * 0.7f + Mth.sin(t * 0.06f) * 0.015f;
        this.head.yRot += yaw - hip;
        this.head.xRot += pitch;

        // die Haare: der Zopf schwingt mit dem Tempo nach hinten, die Zöpfe pendeln
        this.ponytail.xRot += speed * (0.15f + 0.35f * gallop) + Mth.sin(t * 0.09f) * 0.04f;
        this.ponytailTip.xRot += speed * 0.2f * gallop + Mth.sin(t * 0.09f - 0.7f) * 0.05f;
        this.braidL.xRot += Mth.sin(c) * 0.06f * speed - 0.1f * gallop * speed;
        this.braidR.xRot += Mth.sin(c + 0.5f) * 0.06f * speed - 0.1f * gallop * speed;

        // ---- die Arme: hängen leicht nach außen, schwingen im Schritt; der Bogenarm etwas vorn; im Anschlag beide Arme nach vorn
        float swing = Mth.cos(c) * 0.25f * speed * walk;
        float rightX = -0.22f - swing;
        float leftX = swing + 0.05f;
        float rightY = 0.0f;
        float leftY = 0.0f;
        float aim = state.aim;
        if (aim > 0.0f) {
            float aimX = -Mth.HALF_PI + this.head.xRot;
            float aimY = this.head.yRot;
            rightX = Mth.lerp(aim, rightX, aimX);
            leftX = Mth.lerp(aim, leftX, aimX);
            rightY = Mth.lerp(aim, rightY, -0.1f + aimY);
            leftY = Mth.lerp(aim, leftY, 0.1f + aimY + 0.4f + 0.25f * state.draw);
        }
        this.rightArm.xRot += rightX;
        this.leftArm.xRot += leftX;
        this.rightArm.yRot += rightY;
        this.leftArm.yRot += leftY;
        this.rightArm.zRot += 0.07f * (1.0f - aim) + Mth.sin(t * 0.067f) * 0.02f * (1.0f - aim);
        this.leftArm.zRot -= 0.07f * (1.0f - aim) + Mth.sin(t * 0.067f) * 0.02f * (1.0f - aim);

        this.kick(state, t);
    }

    /** Aufbäumen und Treten: vorn hoch, die Vorderbeine angewinkelt, dann schlagen die Hufe nach vorn; der Mensch bleibt aufrecht. */
    private void kick(CentaurRenderState state, float t) {
        float s = Anim.seconds(state.kick, t);
        if (s < 0.0f || s >= 0.9f) {
            return;
        }
        float rear = Anim.bump(s, 0.22f, 0.42f, 0.8f);
        float strike = Anim.bump(s - 0.3f, 0.06f, 0.14f, 0.32f);
        float paw = Mth.sin(s * 22.0f) * 0.25f * rear;
        this.body.xRot -= 0.62f * rear;
        this.leftFront.xRot -= 1.0f * rear + 0.45f * strike + paw;
        this.rightFront.xRot -= 0.85f * rear + 0.45f * strike - paw;
        this.leftFrontShin.xRot += 1.25f * rear - 1.0f * strike;
        this.rightFrontShin.xRot += 1.35f * rear - 1.0f * strike;
        this.leftHind.xRot += 0.5f * rear;
        this.rightHind.xRot += 0.5f * rear;
        this.leftHindShin.xRot -= 0.15f * rear;
        this.rightHindShin.xRot -= 0.15f * rear;
        this.torso.xRot += 0.4f * rear;
        this.tail.xRot += 0.35f * rear;
        this.rightArm.xRot -= 0.5f * rear;
        this.leftArm.xRot -= 0.35f * rear;
    }

    /** Die Hand am Ende des Arms (der Arm ist um seinen Drehpunkt gebaut, die Ebene des Gegenstands rechnet mit einem Pixel daneben). */
    @Override
    public void translateToHand(CentaurRenderState state, HumanoidArm arm, PoseStack poseStack) {
        this.root().translateAndRotate(poseStack);
        this.body.translateAndRotate(poseStack);
        this.torso.translateAndRotate(poseStack);
        ModelPart part = arm == HumanoidArm.LEFT ? this.leftArm : this.rightArm;
        part.translateAndRotate(poseStack);
        poseStack.translate((arm == HumanoidArm.RIGHT ? 1.0f : -1.0f) / 16.0f, 0.0f, 0.0f);
    }
}
