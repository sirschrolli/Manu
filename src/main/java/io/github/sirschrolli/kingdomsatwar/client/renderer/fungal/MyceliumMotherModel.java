package io.github.sirschrolli.kingdomsatwar.client.renderer.fungal;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Die Myzelmutter (3.3.5): sie gleitet, statt zu gehen – der Leib schwebt auf und ab, der Fadenrock wogt und schleppt nach, die langen
 * Arme pendeln, die Glimmhütchen der Krone wiegen sich. Schlafend hängt das Haupt, die Arme baumeln. Der Hieb ist ein Krallenschlag
 * quer von der Seite; für den Myzelriss krallt sie beide Hände in den Boden; für die Glimmblüte reckt sie die Arme empor und die Krone
 * schwillt; für den Fadenkokon webt sie mit beiden Händen; für die Brut bauscht sich der Rock und die Arme weisen hinab; in der
 * Sporennova krümmt sie sich zusammen und reißt dann die Arme auseinander.
 */
public class MyceliumMotherModel extends EntityModel<TombBossRenderState> {
    private final ModelPart skirt;
    private final ModelPart skirtMid;
    private final ModelPart skirtLow;
    private final ModelPart body;
    private final ModelPart veil;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart rightHand;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart leftHand;
    private final ModelPart[] crown = new ModelPart[5];

    public MyceliumMotherModel(ModelPart root) {
        super(root);
        this.skirt = root.getChild("skirt");
        this.skirtMid = this.skirt.getChild("skirt_mid");
        this.skirtLow = this.skirtMid.getChild("skirt_low");
        this.body = root.getChild("body");
        this.veil = this.body.getChild("veil");
        this.head = this.body.getChild("head");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.rightHand = this.rightForearm.getChild("right_hand");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.leftHand = this.leftForearm.getChild("left_hand");
        for (int i = 0; i < this.crown.length; i++) {
            this.crown[i] = this.head.getChild("crown_" + i);
        }
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ Gleiten: der Leib schwebt, der Rock wogt und schleppt nach
        float hover = Mth.sin(t * 0.08f) * 0.5f * wake;
        this.body.y += hover;
        this.skirt.y += hover * 0.6f;
        this.skirt.zRot += Mth.sin(pos * 0.4f) * 0.04f * speed;
        this.skirtMid.xRot += 0.06f * speed + Mth.sin(t * 0.09f) * 0.02f;
        this.skirtLow.xRot += 0.1f * speed + Mth.sin(t * 0.09f - 0.8f) * 0.03f;
        this.skirtLow.zRot += Mth.sin(t * 0.07f) * 0.03f;
        this.body.xRot += 0.08f * speed;
        this.veil.xRot += -0.06f * speed + Mth.sin(t * 0.1f) * 0.02f;
        // die Arme pendeln, die Finger kräuseln sich
        this.rightArm.xRot += Mth.sin(t * 0.06f) * 0.06f - 0.3f * speed;
        this.leftArm.xRot += Mth.sin(t * 0.06f + 1.4f) * 0.06f - 0.3f * speed;
        this.rightForearm.xRot += Mth.sin(t * 0.07f + 0.5f) * 0.08f;
        this.leftForearm.xRot += Mth.sin(t * 0.07f + 2.0f) * 0.08f;
        this.rightHand.xRot += Mth.sin(t * 0.11f) * 0.12f;
        this.leftHand.xRot += Mth.sin(t * 0.11f + 1.0f) * 0.12f;
        for (int i = 0; i < this.crown.length; i++) {
            this.crown[i].zRot += Mth.sin(t * 0.1f + i * 1.3f) * 0.06f;
        }
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * wake;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.7f * wake;

        // ------------------------------------------------------------ Schlaf: das Haupt hängt, die Arme baumeln
        this.head.xRot += 0.45f * sleep;
        this.body.xRot += 0.15f * sleep;
        this.rightForearm.xRot += 0.35f * sleep;
        this.leftForearm.xRot += 0.35f * sleep;

        // ------------------------------------------------------------ der Hieb: ein Krallenschlag quer von der Seite
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.65f) {
            float raise = Anim.bump(a, 0.15f, 0.2f, 0.3f);
            float swipe = Anim.bump(a - 0.2f, 0.06f, 0.15f, 0.4f);
            this.rightArm.xRot += -1.8f * raise - 0.6f * swipe;
            this.rightArm.zRot += 0.7f * raise - 0.9f * swipe;
            this.rightHand.xRot += -0.5f * raise;
            this.body.yRot += 0.3f * raise - 0.45f * swipe;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Myzelriss: vorgebeugt, beide Hände krallen sich in den Boden (0,7 s)
                float reach = Anim.bump(s, 0.4f, 0.6f, 0.72f);
                float claw = Anim.bump(s - 0.62f, 0.08f, 0.5f, 0.8f);
                this.body.xRot += 0.15f * reach + 0.4f * claw;
                this.rightArm.xRot += -1.2f * reach - 0.3f * claw;
                this.leftArm.xRot += -1.2f * reach - 0.3f * claw;
                this.rightForearm.xRot += 0.5f * claw;
                this.leftForearm.xRot += 0.5f * claw;
                this.rightHand.xRot += -0.6f * reach + 0.6f * claw;
                this.leftHand.xRot += -0.6f * reach + 0.6f * claw;
                this.head.xRot += -0.2f * claw;
            }
            case 2 -> {
                // Glimmblüte: die Arme empor, das Haupt in den Nacken, die Krone schwillt
                float up = Anim.bump(s, 0.5f, 1.1f, 1.5f);
                this.rightArm.xRot += -2.6f * up;
                this.leftArm.xRot += -2.6f * up;
                this.rightArm.zRot += 0.3f * up;
                this.leftArm.zRot += -0.3f * up;
                this.rightForearm.xRot += 0.3f * up;
                this.leftForearm.xRot += 0.3f * up;
                this.body.xRot += -0.25f * up;
                this.head.xRot += -0.4f * up;
                for (ModelPart cap : this.crown) {
                    float grow = 1.0f + 0.35f * up;
                    cap.xScale = grow;
                    cap.yScale = grow;
                    cap.zScale = grow;
                }
            }
            case 3 -> {
                // Fadenkokon: sie webt mit beiden Händen vor der Brust
                float weave = Anim.bump(s, 0.3f, 2.9f, 3.4f);
                float circle = t * 0.45f;
                this.rightArm.xRot += (-1.3f + Mth.sin(circle) * 0.25f) * weave;
                this.leftArm.xRot += (-1.3f + Mth.cos(circle) * 0.25f) * weave;
                this.rightArm.zRot += (-0.35f + Mth.cos(circle) * 0.15f) * weave;
                this.leftArm.zRot += (0.35f - Mth.sin(circle) * 0.15f) * weave;
                this.rightHand.xRot += Mth.sin(circle * 1.7f) * 0.4f * weave;
                this.leftHand.xRot += Mth.cos(circle * 1.7f) * 0.4f * weave;
                this.head.xRot += 0.15f * weave;
            }
            case 4 -> {
                // Brut: der Rock bauscht sich, die Arme weisen hinab
                float swell = Anim.bump(s, 0.5f, 1.3f, 1.7f);
                float puff = 1.0f + 0.12f * swell + Mth.sin(t * 0.6f) * 0.03f * swell;
                this.skirtLow.xScale = puff;
                this.skirtLow.zScale = puff;
                this.skirtMid.xScale = 1.0f + 0.06f * swell;
                this.skirtMid.zScale = 1.0f + 0.06f * swell;
                this.rightArm.zRot += 0.55f * swell;
                this.leftArm.zRot += -0.55f * swell;
                this.rightArm.xRot += 0.2f * swell;
                this.leftArm.xRot += 0.2f * swell;
                this.head.xRot += 0.3f * swell;
            }
            case 5 -> {
                // Sporennova: zusammenkrümmen (1,1 s), dann die Arme auseinanderreißen
                float curl = Anim.bump(s, 0.8f, 1.0f, 1.1f);
                float burst = Anim.bump(s - 1.05f, 0.06f, 0.35f, 0.7f);
                this.body.xRot += 0.45f * curl - 0.35f * burst;
                this.rightArm.xRot += -0.9f * curl - 0.4f * burst;
                this.leftArm.xRot += -0.9f * curl - 0.4f * burst;
                this.rightArm.zRot += -0.5f * curl + 1.5f * burst;
                this.leftArm.zRot += 0.5f * curl - 1.5f * burst;
                this.head.xRot += 0.3f * curl - 0.5f * burst;
                this.skirtLow.xScale = 1.0f + 0.1f * burst;
                this.skirtLow.zScale = 1.0f + 0.1f * burst;
            }
            default -> { }
        }
    }
}
