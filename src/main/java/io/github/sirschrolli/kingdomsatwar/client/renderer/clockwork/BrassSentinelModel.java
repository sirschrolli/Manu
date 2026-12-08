package io.github.sirschrolli.kingdomsatwar.client.renderer.clockwork;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Messingwächter (3.3.6): schlafend steht er vornübergesunken, die Hämmer am Boden, die Zeiger in seiner Brust stehen. Wach stampft
 * er schwer auf seinen Kolbenbeinen, der Brustkessel schaukelt, die Zeiger laufen (in Rage rast der Minutenzeiger). Der Hieb kommt von
 * oben mit dem rechten Hammer; zum Dampfstoß reißt er die Arme hoch und auseinander und stößt sie dann herab; zur Sägespur schlägt er
 * den rechten Hammer in den Boden; für die Dampfschlote reckt er beide Hämmer in die Luft; für die Roller beugt er sich tief vor; beim
 * Magnetsog streckt er die Arme weit nach vorn, und die Zeiger wirbeln.
 */
public class BrassSentinelModel extends EntityModel<TombBossRenderState> {
    private final ModelPart hips;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart hourHand;
    private final ModelPart minuteHand;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart rightShin;
    private final ModelPart leftLeg;
    private final ModelPart leftShin;

    public BrassSentinelModel(ModelPart root) {
        super(root);
        this.hips = root.getChild("hips");
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        ModelPart dial = this.body.getChild("dial");
        this.hourHand = dial.getChild("hand_hour");
        this.minuteHand = dial.getChild("hand_minute");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightLeg = root.getChild("right_leg");
        this.rightShin = this.rightLeg.getChild("right_shin");
        this.leftLeg = root.getChild("left_leg");
        this.leftShin = this.leftLeg.getChild("left_shin");
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ die Zeiger in der Brust (schlafend stehen sie, in Rage rast die Minute)
        this.minuteHand.zRot = -t * (state.enraged ? 0.35f : 0.06f) * wake;
        this.hourHand.zRot = -t * 0.005f * wake - 1.2f;

        // ------------------------------------------------------------ Gang: schwere Kolbenschritte, der Kessel schaukelt
        float step = Mth.cos(pos * 0.5f);
        float lift = Mth.sin(pos * 0.5f);
        this.rightLeg.xRot += step * 0.6f * speed;
        this.leftLeg.xRot -= step * 0.6f * speed;
        this.rightShin.xRot += Math.max(0.0f, -lift) * 0.5f * speed;
        this.leftShin.xRot += Math.max(0.0f, lift) * 0.5f * speed;
        this.rightArm.xRot -= step * 0.35f * speed;
        this.leftArm.xRot += step * 0.35f * speed;
        float fall = Math.abs(lift);
        this.body.y += (1.0f - fall) * 0.8f * speed;
        this.hips.y += (1.0f - fall) * 0.6f * speed;
        this.body.zRot += lift * 0.05f * speed;
        this.body.xRot += Mth.sin(t * 0.06f) * 0.015f * wake;
        this.head.yRot += Mth.clamp(state.yRot, -35.0f, 35.0f) * Anim.DEG * wake;
        this.head.xRot += Mth.clamp(state.xRot, -20.0f, 20.0f) * Anim.DEG * 0.5f * wake;
        // die Arme hängen ein wenig vom Leib ab (die Hämmer sind schwer)
        this.rightArm.zRot += 0.12f;
        this.leftArm.zRot += -0.12f;
        this.rightForearm.xRot += -0.2f;
        this.leftForearm.xRot += -0.2f;

        // ------------------------------------------------------------ Schlaf: vornübergesunken, die Hämmer am Boden
        this.body.xRot += 0.3f * sleep;
        this.body.y += 1.4f * sleep;
        this.head.xRot += 0.4f * sleep;
        this.rightArm.xRot += 0.2f * sleep;
        this.leftArm.xRot += 0.2f * sleep;
        this.rightForearm.xRot += 0.25f * sleep;
        this.leftForearm.xRot += 0.25f * sleep;

        // ------------------------------------------------------------ der Hieb: der rechte Hammer von oben
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.7f) {
            float raise = Anim.bump(a, 0.18f, 0.24f, 0.32f);
            float smash = Anim.bump(a - 0.24f, 0.07f, 0.16f, 0.42f);
            this.rightArm.xRot += -2.7f * raise + 1.8f * smash;
            this.rightForearm.xRot += -0.5f * raise + 0.3f * smash;
            this.body.yRot += 0.25f * raise - 0.3f * smash;
            this.body.xRot += -0.08f * raise + 0.25f * smash;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Dampfstoß: die Arme hoch und auseinander (1 s), dann herab – der Kessel bläht sich
                float open = Anim.bump(s, 0.7f, 0.95f, 1.05f);
                float burst = Anim.bump(s - 0.98f, 0.05f, 0.2f, 0.5f);
                this.rightArm.zRot += 1.0f * open - 0.3f * burst;
                this.leftArm.zRot += -1.0f * open + 0.3f * burst;
                this.rightArm.xRot += -0.8f * open + 0.4f * burst;
                this.leftArm.xRot += -0.8f * open + 0.4f * burst;
                this.body.xRot += -0.2f * open + 0.3f * burst;
                this.head.xRot += -0.3f * open;
                float puff = 1.0f + 0.05f * open + 0.06f * burst;
                this.body.xScale = puff;
                this.body.zScale = puff;
                this.body.y += 1.2f * burst;
            }
            case 2 -> {
                // Sägespur: den rechten Hammer hoch (0,6 s), dann in den Boden
                float raise = Anim.bump(s, 0.45f, 0.58f, 0.68f);
                float smash = Anim.bump(s - 0.62f, 0.06f, 0.5f, 0.9f);
                this.rightArm.xRot += -2.8f * raise + 0.5f * smash;
                this.rightForearm.xRot += -0.4f * raise + 0.4f * smash;
                this.body.xRot += -0.15f * raise + 0.5f * smash;
                this.body.yRot += 0.2f * raise - 0.25f * smash;
                this.body.y += 1.4f * smash;
                this.leftArm.zRot += -0.4f * smash;
            }
            case 3 -> {
                // Dampfschlote: beide Hämmer in die Luft, den Kopf in den Nacken
                float reach = Anim.bump(s, 0.6f, 1.15f, 1.45f);
                this.rightArm.xRot += -2.9f * reach;
                this.leftArm.xRot += -2.9f * reach;
                this.rightArm.zRot += -0.25f * reach;
                this.leftArm.zRot += 0.25f * reach;
                this.body.xRot += -0.2f * reach;
                this.head.xRot += -0.45f * reach;
            }
            case 4 -> {
                // Roller: tief vorgebeugt, die Arme nach hinten
                float bow = Anim.bump(s, 0.5f, 1.2f, 1.5f);
                this.body.xRot += 0.6f * bow;
                this.head.xRot += -0.3f * bow;
                this.rightArm.xRot += 0.6f * bow;
                this.leftArm.xRot += 0.6f * bow;
                this.body.y += 1.0f * bow;
            }
            case 5 -> {
                // Magnetsog: die Arme weit nach vorn, er zittert, die Zeiger wirbeln
                float pull = Anim.bump(s, 0.3f, 1.5f, 1.9f);
                this.rightArm.xRot += -1.35f * pull;
                this.leftArm.xRot += -1.35f * pull;
                this.rightArm.zRot += 0.45f * pull;
                this.leftArm.zRot += -0.45f * pull;
                this.body.zRot += Mth.sin(t * 2.7f) * 0.03f * pull;
                this.minuteHand.zRot += -s * 9.0f * pull;
                this.hourHand.zRot += -s * 3.0f * pull;
            }
            default -> { }
        }
    }
}
