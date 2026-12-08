package io.github.sirschrolli.kingdomsatwar.client.renderer.fungal;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Pilzkoloss (3.3.5): schlafend steht er zusammengesunken da, den Hut tief gesenkt, die Fäuste am Boden. Wach stampft er schwer,
 * der Hut wippt nach, die Pilze auf Armen und Buckel zittern bei jedem Schritt. Der Hieb kommt von oben; zum Sporenstampfer reißt er
 * ein Bein hoch und tritt zu; zur Sporenblüte breitet er die Arme und wirft den Hut in den Nacken; für den Wurzelriss hebt er beide
 * Fäuste und schlägt sie in den Boden; für die Puffer beugt er sich vor und schüttelt den Hut; im Sporensturm dreht er sich mit
 * ausgebreiteten Armen.
 */
public class FungalColossusModel extends EntityModel<TombBossRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart cap;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart[] shrooms;

    public FungalColossusModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.cap = this.head.getChild("cap");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.chest.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        this.shrooms = new ModelPart[] {this.rightArm.getChild("shroom_a"), this.chest.getChild("shroom_b"), this.chest.getChild("shroom_c"),
                this.leftForearm.getChild("shroom_d")};
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ Gang: schwere Schritte, der Hut wippt nach
        float step = Mth.cos(pos * 0.5f);
        float fall = Math.abs(Mth.sin(pos * 0.5f));
        this.rightLeg.xRot += step * 0.75f * speed;
        this.leftLeg.xRot -= step * 0.75f * speed;
        this.rightArm.xRot -= step * 0.45f * speed;
        this.leftArm.xRot += step * 0.45f * speed;
        this.chest.zRot += Mth.sin(pos * 0.5f) * 0.06f * speed;
        this.chest.yRot += Mth.sin(pos * 0.5f) * 0.05f * speed;
        this.body.y += (1.0f - fall) * 0.9f * speed;
        this.cap.xRot += (1.0f - fall) * 0.06f * speed;
        this.chest.xRot += Mth.sin(t * 0.05f) * 0.02f * wake;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * wake;
        this.head.xRot += Mth.clamp(state.xRot, -20.0f, 20.0f) * Anim.DEG * 0.6f * wake;
        float tremble = (1.0f - fall) * speed * 0.12f;
        for (int i = 0; i < this.shrooms.length; i++) {
            this.shrooms[i].zRot += Mth.sin(t * 0.09f + i * 1.7f) * 0.05f + Mth.sin(t * 1.3f + i) * tremble;
        }

        // ------------------------------------------------------------ Schlaf: zusammengesunken, der Hut tief gesenkt
        this.chest.xRot += 0.2f * sleep;
        this.head.xRot += 0.35f * sleep;
        this.rightArm.xRot += 0.15f * sleep;
        this.leftArm.xRot += 0.15f * sleep;
        this.rightForearm.xRot += 0.1f * sleep;
        this.leftForearm.xRot += 0.1f * sleep;
        this.body.y += 0.8f * sleep;

        // ------------------------------------------------------------ der Hieb: die Rechte von oben
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.7f) {
            float raise = Anim.bump(a, 0.18f, 0.24f, 0.32f);
            float smash = Anim.bump(a - 0.24f, 0.07f, 0.16f, 0.42f);
            this.rightArm.xRot += -2.6f * raise + 1.9f * smash;
            this.rightForearm.xRot += -0.5f * raise + 0.2f * smash;
            this.chest.yRot += 0.25f * raise - 0.3f * smash;
            this.chest.xRot += -0.1f * raise + 0.25f * smash;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Sporenstampfer: ein Bein hoch (1 s), dann der Tritt
                float lift = Anim.bump(s, 0.7f, 0.9f, 1.0f);
                float stomp = Anim.bump(s - 0.95f, 0.05f, 0.2f, 0.5f);
                this.rightLeg.xRot += -1.2f * lift;
                this.body.y += -1.2f * lift + 1.6f * stomp;
                this.chest.xRot += -0.15f * lift + 0.25f * stomp;
                this.rightArm.zRot += 0.6f * lift;
                this.leftArm.zRot += -0.6f * lift;
                this.cap.y += 0.8f * stomp;
                this.cap.xRot += 0.12f * stomp;
            }
            case 2 -> {
                // Sporenblüte: die Arme weit, den Hut in den Nacken, der Hut bläht sich
                float open = Anim.bump(s, 0.5f, 1.1f, 1.5f);
                float burst = Anim.bump(s - 1.05f, 0.05f, 0.15f, 0.4f);
                this.rightArm.zRot += 1.1f * open;
                this.leftArm.zRot += -1.1f * open;
                this.rightArm.xRot += -0.6f * open;
                this.leftArm.xRot += -0.6f * open;
                this.chest.xRot += -0.3f * open;
                this.head.xRot += -0.35f * open;
                float bloom = 1.0f + 0.06f * open + 0.08f * burst;
                this.cap.xScale = bloom;
                this.cap.zScale = bloom;
            }
            case 3 -> {
                // Wurzelriss: beide Fäuste über den Kopf (0,7 s), dann in den Boden
                float lift = Anim.bump(s, 0.5f, 0.62f, 0.72f);
                float smash = Anim.bump(s - 0.66f, 0.06f, 0.4f, 0.75f);
                this.rightArm.xRot += -2.9f * lift - 0.9f * smash;
                this.leftArm.xRot += -2.9f * lift - 0.9f * smash;
                this.rightArm.zRot += -0.2f * lift;
                this.leftArm.zRot += 0.2f * lift;
                this.rightForearm.xRot += -0.4f * lift;
                this.leftForearm.xRot += -0.4f * lift;
                this.chest.xRot += -0.3f * lift + 0.65f * smash;
                this.body.y += 1.8f * smash;
                this.head.xRot += -0.15f * lift + 0.25f * smash;
            }
            case 4 -> {
                // Puffer: vorgebeugt, er schüttelt den Hut
                float bow = Anim.bump(s, 0.35f, 1.0f, 1.4f);
                this.chest.xRot += 0.45f * bow;
                this.head.xRot += 0.3f * bow;
                this.cap.zRot += Mth.sin(t * 1.6f) * 0.16f * bow;
                this.cap.xRot += Mth.cos(t * 1.3f) * 0.08f * bow;
                this.rightArm.zRot += 0.3f * bow;
                this.leftArm.zRot += -0.3f * bow;
            }
            case 5 -> {
                // Sporensturm: die Arme ausgebreitet, er dreht sich
                float spread = Anim.bump(s, 0.25f, 1.2f, 1.6f);
                this.rightArm.zRot += 1.45f * spread;
                this.leftArm.zRot += -1.45f * spread;
                this.body.yRot += s * 8.0f * spread;
                this.head.xRot += -0.15f * spread;
                this.cap.zRot += Mth.sin(t * 0.9f) * 0.08f * spread;
            }
            default -> { }
        }
    }
}
