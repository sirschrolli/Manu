package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.KoboldRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Der Kobold (3.4.2): trippelt auf kurzen Beinen, der Leib wippt und wackelt, die Zipfelmütze schlenkert mit ihrem Glöckchen, der
 * Schwanz pendelt. Schleicht er sich an, duckt er sich tief, die Knie gebeugt, die Hände gierig vorgestreckt; greift er zu, schnellt der
 * rechte Arm vor (dorthin, wohin er schaut). Seine Hacke steckt im Gürtel; zum Graben nimmt er sie in die Hand, holt über den Kopf aus
 * und schlägt im Takt der Schläge zu. Trägt er eine Fackel, hält er sie aufrecht neben dem Kopf, die Flamme flackert. Sein Sack wächst
 * mit der Beute.
 */
public class KoboldModel extends EntityModel<KoboldRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart capTip;
    private final ModelPart capMid;
    private final ModelPart capEnd;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart pick;
    private final ModelPart pickBelt;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart torch;
    private final ModelPart[] flames = new ModelPart[3];
    private final ModelPart rightLeg;
    private final ModelPart rightShin;
    private final ModelPart leftLeg;
    private final ModelPart leftShin;
    private final ModelPart sack;
    private final ModelPart tail;
    private final ModelPart tailEnd;

    public KoboldModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        ModelPart cap = this.head.getChild("cap");
        this.capTip = cap.getChild("cap_tip");
        this.capMid = this.capTip.getChild("cap_mid");
        this.capEnd = this.capMid.getChild("cap_end");
        this.rightEar = this.head.getChild("right_ear");
        this.leftEar = this.head.getChild("left_ear");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.pick = this.rightForearm.getChild("pick");
        this.pickBelt = this.body.getChild("pick_belt");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.torch = this.leftForearm.getChild("torch");
        this.flames[0] = this.torch.getChild("torch_fire");
        this.flames[1] = this.torch.getChild("torch_soul");
        this.flames[2] = this.torch.getChild("torch_copper");
        this.rightLeg = this.body.getChild("right_leg");
        this.rightShin = this.rightLeg.getChild("right_shin");
        this.leftLeg = this.body.getChild("left_leg");
        this.leftShin = this.leftLeg.getChild("left_shin");
        this.sack = this.body.getChild("sack");
        this.tail = this.body.getChild("tail");
        this.tailEnd = this.tail.getChild("tail_end");
    }

    @Override
    public void setupAnim(KoboldRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float phase = state.walkAnimationPos * 0.9f;
        float prowl = state.prowl;
        float dig = state.dig;
        float carry = state.carry;

        // der Blick
        this.head.yRot += Mth.clamp(state.yRot, -60.0f, 60.0f) * Anim.DEG * 0.8f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.7f;

        // trippeln: kurze Beine im schnellen Takt, der Leib wippt, wackelt und läuft vornüber; dazu ruhiges Atmen
        float swing = Mth.sin(phase) * 0.95f * speed;
        this.rightLeg.xRot += swing;
        this.leftLeg.xRot -= swing;
        this.rightShin.xRot += Math.max(0.0f, Mth.sin(phase + 1.2f)) * 0.7f * speed;
        this.leftShin.xRot += Math.max(0.0f, -Mth.sin(phase + 1.2f)) * 0.7f * speed;
        this.body.y -= Math.abs(Mth.cos(phase)) * 0.7f * speed;
        this.body.y += Mth.sin(t * 0.1f) * 0.15f;
        this.body.zRot += Mth.sin(phase) * 0.07f * speed;
        this.body.xRot += 0.12f * speed;
        this.rightArm.xRot -= swing * 0.8f * (1.0f - dig);
        this.leftArm.xRot += swing * 0.8f * (1.0f - carry);

        // geduckt anschleichen: tief, die Knie gebeugt, die Hände gierig vorgestreckt
        if (prowl > 0.0f) {
            this.body.xRot += 0.45f * prowl;
            this.body.y += 0.7f * prowl;
            this.head.xRot -= 0.45f * prowl;
            this.rightLeg.xRot -= 0.95f * prowl;
            this.leftLeg.xRot -= 0.95f * prowl;
            this.rightShin.xRot += 1.0f * prowl;
            this.leftShin.xRot += 1.0f * prowl;
            this.rightArm.xRot -= 0.9f * prowl * (1.0f - dig);
            this.rightForearm.xRot -= 0.6f * prowl;
            this.rightForearm.zRot += Mth.sin(t * 0.5f) * 0.1f * prowl;
            this.leftArm.xRot -= 0.9f * prowl * (1.0f - carry);
            this.leftForearm.xRot -= 0.6f * prowl * (1.0f - carry);
            this.rightEar.yRot -= 0.3f * prowl;              // die Ohren lauschen nach vorn
            this.leftEar.yRot += 0.3f * prowl;
        }

        // die Fackel: der linke Arm hält sie ein wenig vor und zur Seite, neben den Kopf
        if (carry > 0.0f) {
            this.leftArm.xRot += (-0.26f + Mth.sin(t * 0.1f) * 0.03f) * carry;
            this.leftArm.zRot -= 0.6f * carry;
            this.leftForearm.xRot -= 0.84f * carry;
        }

        // die Hacke: steckt im Gürtel; zum Graben nimmt er sie in die Hand, holt über den Kopf aus und schlägt im Takt der Schläge zu
        // (alle halbe Sekunde einer)
        this.pick.visible = dig > 0.3f;
        this.pickBelt.visible = !this.pick.visible;
        if (dig > 0.0f) {
            float since = Anim.seconds(state.hit, t);
            float p = since < 0.0f ? 1.0f : Math.min(1.0f, since / 0.5f);
            float raise = p < 0.75f ? Mth.sin(p / 0.75f * Mth.HALF_PI) : Mth.cos((p - 0.75f) / 0.25f * Mth.HALF_PI);
            this.rightArm.xRot = Mth.lerp(dig, this.rightArm.xRot, -0.7f - 1.6f * raise);
            this.rightForearm.xRot = Mth.lerp(dig, this.rightForearm.xRot, -0.2f - 0.6f * raise);
            this.pick.xRot += Mth.HALF_PI * dig;
            this.body.xRot += (0.18f * (1.0f - raise) - 0.06f) * dig;
            this.head.xRot -= 0.1f * dig;
        }

        // zugreifen: der rechte Arm schnellt vor – dorthin, wohin er schaut (zu einer Fackel an der Wand hinauf)
        float snatch = Anim.seconds(state.snatch, t);
        if (snatch >= 0.0f && snatch < 0.6f) {
            float g = Anim.bump(snatch, 0.08f, 0.18f, 0.6f);
            this.rightArm.xRot -= (1.5f + Math.max(0.0f, -state.xRot) * Anim.DEG * 1.2f) * g;
            this.rightForearm.xRot += 0.5f * g;
            this.body.xRot += 0.15f * g;
            this.head.xRot -= 0.1f * g;
        }

        // der Sack wächst mit der Beute und hüpft beim Laufen
        float fill = state.sack;
        this.sack.xScale = 0.55f + 0.5f * fill;
        this.sack.yScale = 0.5f + 0.55f * fill;
        this.sack.zScale = 0.5f + 0.55f * fill;
        this.sack.xRot += Mth.sin(phase * 2.0f) * 0.06f * speed;

        // die Zipfelmütze schlenkert (das Glöckchen am Ende), beim Rennen weht sie nach hinten
        this.capTip.xRot -= 0.2f * speed;
        this.capTip.zRot += Mth.sin(phase) * 0.08f * speed + Mth.sin(t * 0.07f) * 0.04f;
        this.capMid.xRot += Mth.sin(t * 0.09f + 0.5f) * 0.06f - 0.15f * speed;
        this.capEnd.xRot += Mth.sin(t * 0.09f + 1.0f) * 0.1f - 0.1f * speed;
        this.capEnd.zRot += Mth.sin(phase + 0.8f) * 0.12f * speed;

        // die Ohren: zucken ab und zu, beim Rennen angelegt
        this.rightEar.yRot += 0.35f * speed;
        this.leftEar.yRot -= 0.35f * speed;
        this.rightEar.zRot += (Mth.sin(t * 0.9f) > 0.96f ? 0.3f : 0.0f) + Mth.sin(t * 0.13f) * 0.04f;
        this.leftEar.zRot -= Mth.sin(t * 0.11f + 1.0f) * 0.04f;

        // der Schwanz pendelt
        this.tail.yRot += Mth.sin(t * 0.12f) * 0.25f + Mth.sin(phase) * 0.35f * speed;
        this.tail.xRot += 0.2f * speed;
        this.tailEnd.yRot += Mth.sin(t * 0.12f - 0.7f) * 0.3f;

        // die Fackel steht aufrecht in der Faust, wie auch Leib und Arm sich bewegen; die Flamme flackert
        this.torch.visible = state.torch != Kobold.TORCH_NONE;
        if (this.torch.visible) {
            Quaternionf held = new Quaternionf().rotationZYX(this.body.zRot, this.body.yRot, this.body.xRot)
                    .rotateZYX(this.leftArm.zRot, this.leftArm.yRot, this.leftArm.xRot)
                    .rotateZYX(this.leftForearm.zRot, this.leftForearm.yRot, this.leftForearm.xRot);
            Vector3f upright = held.conjugate().getEulerAnglesZYX(new Vector3f());
            this.torch.setRotation(upright.x, upright.y, upright.z);
        }
        for (int i = 0; i < this.flames.length; i++) {
            ModelPart flame = this.flames[i];
            flame.visible = state.torch == i + 1;
            float flicker = 1.0f + Mth.sin(t * 1.3f + i) * 0.12f + Mth.sin(t * 2.9f + 1.0f) * 0.07f;
            flame.yScale = flicker;
            flame.xScale = flame.zScale = 1.0f / Mth.sqrt(flicker);
        }
    }
}
