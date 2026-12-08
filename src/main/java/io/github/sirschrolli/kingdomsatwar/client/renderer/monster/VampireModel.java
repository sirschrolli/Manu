package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Vampir: ein aufrechter, gemessener Gang – die Arme schwingen knapp, der Umhang weht hinter ihm, je schneller er geht,
 * desto höher; im Stand atmet er kaum, der Umhang bewegt sich leise. Jagt er, hebt er die Krallenhände halb vor die Brust
 * und schiebt den Kopf vor. Beim Biss reißt er beide Hände nach vorn, beugt sich vor und stößt den Kopf herab. Beim
 * Schattenschritt hüllt er sich in den Umhang (der rechte Arm zieht ihn vor das Gesicht), beim Auftauchen breitet er die
 * Arme aus, und der Umhang bauscht sich auf wie Fledermausflügel.
 */
public class VampireModel extends EntityModel<VampireRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart collar;
    private final ModelPart cape;
    private final ModelPart capeLower;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;
    private final ModelPart leftEar;
    private final ModelPart rightEar;

    public VampireModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.collar = this.body.getChild("collar");
        this.cape = this.body.getChild("cape");
        this.capeLower = this.cape.getChild("cape_lower");
        this.leftArm = this.body.getChild("left_arm");
        this.rightArm = this.body.getChild("right_arm");
        this.leftLeg = root.getChild("left_leg");
        this.rightLeg = root.getChild("right_leg");
        this.leftEar = this.head.getChild("left_ear");
        this.rightEar = this.head.getChild("right_ear");
    }

    @Override
    public void setupAnim(VampireRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float hunt = state.hunt;

        // ------------------------------------------------------------ Gang
        float stride = pos * 0.6662f;
        this.leftLeg.xRot += Mth.cos(stride) * 0.95f * speed;
        this.rightLeg.xRot += Mth.cos(stride + Mth.PI) * 0.95f * speed;
        this.leftArm.xRot += Mth.cos(stride + Mth.PI) * 0.4f * speed * (1.0f - hunt);
        this.rightArm.xRot += Mth.cos(stride) * 0.4f * speed * (1.0f - hunt);
        this.body.yRot += Mth.cos(stride) * 0.05f * speed;
        // er atmet kaum
        this.body.xRot += Mth.sin(t * 0.05f) * 0.012f;
        this.leftArm.zRot += -0.04f - Mth.sin(t * 0.06f) * 0.02f;
        this.rightArm.zRot += 0.04f + Mth.sin(t * 0.06f) * 0.02f;
        // der Umhang weht hinter ihm her (je schneller, desto höher), sonst bewegt er sich leise
        float wind = 0.25f + speed;
        this.cape.xRot += speed * 0.6f + Mth.sin(t * 0.21f + pos * 0.4f) * 0.04f * wind;
        this.capeLower.xRot += speed * 0.45f + Mth.sin(t * 0.27f + 1.3f + pos * 0.4f) * 0.07f * wind;
        this.cape.zRot += Mth.sin(t * 0.13f) * 0.015f;

        // ------------------------------------------------------------ Jagd: Krallenhände vor der Brust, Kopf vor
        if (hunt > 0.001f) {
            this.leftArm.xRot += (-1.05f + Mth.sin(t * 0.25f) * 0.06f) * hunt;
            this.rightArm.xRot += (-1.05f + Mth.sin(t * 0.25f + 1.6f) * 0.06f) * hunt;
            this.leftArm.zRot += -0.18f * hunt;
            this.rightArm.zRot += 0.18f * hunt;
            this.leftArm.yRot += -0.2f * hunt;
            this.rightArm.yRot += 0.2f * hunt;
            this.body.xRot += 0.12f * hunt;
            this.head.xRot += -0.1f * hunt;
        }

        // ------------------------------------------------------------ Kopf und Ohren
        this.head.yRot += Mth.clamp(state.yRot, -60.0f, 60.0f) * DEG;
        this.head.xRot += Mth.clamp(state.xRot, -40.0f, 40.0f) * DEG;
        this.leftEar.zRot += Mth.sin(t * 0.11f) > 0.97f ? -0.15f : 0.0f;

        // ------------------------------------------------------------ Biss
        float bite = Anim.seconds(state.bite, t);
        if (bite >= 0.0f && bite < 0.7f) {
            float reach = Anim.bump(bite, 0.1f, 0.2f, 0.4f);
            float strike = Anim.bump(bite - 0.12f, 0.08f, 0.16f, 0.45f);
            this.leftArm.xRot += -1.6f * reach;
            this.rightArm.xRot += -1.6f * reach;
            this.leftArm.zRot += 0.35f * reach;
            this.rightArm.zRot += -0.35f * reach;
            this.body.xRot += 0.3f * strike + 0.08f * reach;
            this.head.xRot += 0.45f * strike - 0.25f * reach;
            this.cape.xRot += 0.25f * strike;
        }

        // ------------------------------------------------------------ Schattenschritt: in den Umhang gehüllt
        float vanish = Anim.seconds(state.vanish, t);
        if (vanish >= 0.0f && vanish < 0.6f) {
            float k = Anim.bump(vanish, 0.12f, 0.6f, 0.6f);
            this.rightArm.xRot += -1.7f * k;
            this.rightArm.yRot += 0.75f * k;
            this.rightArm.zRot += 0.25f * k;
            this.leftArm.xRot += -0.5f * k;
            this.body.yRot += 0.35f * k;
            this.cape.xRot += -0.2f * k;
            this.collar.xRot += -0.15f * k;
            this.head.xRot += 0.2f * k;
        }

        // ------------------------------------------------------------ Auftauchen: Arme weit, der Umhang bauscht sich
        float appear = Anim.seconds(state.appear, t);
        if (appear >= 0.0f && appear < 0.9f) {
            float k = Anim.bump(appear, 0.08f, 0.25f, 0.85f);
            this.leftArm.zRot += -1.25f * k;
            this.rightArm.zRot += 1.25f * k;
            this.leftArm.xRot += -0.3f * k;
            this.rightArm.xRot += -0.3f * k;
            this.cape.xRot += 0.85f * k;
            this.capeLower.xRot += 0.5f * k;
            this.body.xRot += -0.12f * k;
            this.head.xRot += -0.15f * k;
        }
    }
}
