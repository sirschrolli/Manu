package io.github.sirschrolli.kingdomsatwar.client.renderer.clockwork;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Uhrmacher (3.3.6): schlafend steht er gebückt über seiner Taschenuhr, die Messingarme zusammengefaltet. Wach geht er aufrecht und
 * ruhig, die Messingarme wiegen sich über seinen Schultern, die Zangen schnappen, und der Zeiger seiner Taschenuhr läuft rückwärts (in
 * Rage rasend). Der Hieb ist ein Stich mit der Pinzette, und die rechte Zange stößt mit zu; zum Zeitsprung duckt er sich, dann stoßen
 * beide Zangen vor; für den Zeitstillstand hebt er die Rechte und hält die Zeit an; für den Zahnradregen reckt er Arme und Zangen in die
 * Höhe und wirft sie herab; für die Aufziehsoldaten drehen die Zangen große Schlüssel in der Luft; zum Mitternachtsschlag breitet er die
 * Arme, wirft den Kopf zurück – und der Zeiger wirbelt.
 */
public class ClockmakerModel extends EntityModel<TombBossRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart watchHand;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart mechRight;
    private final ModelPart mechRightFore;
    private final ModelPart pincerRight;
    private final ModelPart mechLeft;
    private final ModelPart mechLeftFore;
    private final ModelPart pincerLeft;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public ClockmakerModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.watchHand = this.body.getChild("watch").getChild("watch_hand");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.mechRight = this.body.getChild("mech_right");
        this.mechRightFore = this.mechRight.getChild("mech_right_fore");
        this.pincerRight = this.mechRightFore.getChild("pincer_right");
        this.mechLeft = this.body.getChild("mech_left");
        this.mechLeftFore = this.mechLeft.getChild("mech_left_fore");
        this.pincerLeft = this.mechLeftFore.getChild("pincer_left");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ die Taschenuhr: der Zeiger läuft rückwärts
        this.watchHand.zRot = t * (state.enraged ? 0.4f : 0.08f) * wake;

        // ------------------------------------------------------------ Gang: aufrecht und ruhig; die Messingarme wiegen sich, die Zangen schnappen
        float step = Mth.cos(pos * 0.6f);
        this.rightLeg.xRot += step * 0.7f * speed;
        this.leftLeg.xRot -= step * 0.7f * speed;
        this.rightArm.xRot -= step * 0.4f * speed;
        this.leftArm.xRot += step * 0.4f * speed;
        this.body.y -= Math.abs(Mth.sin(pos * 0.6f)) * 0.4f * speed;
        this.head.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Anim.DEG * wake;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.6f * wake;
        this.mechRight.zRot += Mth.sin(t * 0.07f) * 0.06f * wake;
        this.mechLeft.zRot += Mth.sin(t * 0.07f + 1.6f) * 0.06f * wake;
        this.mechRightFore.xRot += Mth.sin(t * 0.09f) * 0.08f * wake;
        this.mechLeftFore.xRot += Mth.sin(t * 0.09f + 2.1f) * 0.08f * wake;
        float snap = Math.max(0.0f, Mth.sin(t * 0.23f)) * 0.5f * wake;
        this.pincerRight.zRot += snap;
        this.pincerLeft.zRot -= Math.max(0.0f, Mth.sin(t * 0.23f + 2.0f)) * 0.5f * wake;
        // die Rechte hält die Pinzette ein wenig vor sich
        this.rightArm.xRot += -0.2f;
        this.rightForearm.xRot += -0.5f;

        // ------------------------------------------------------------ Schlaf: gebückt über der Uhr, die Messingarme zusammengefaltet
        this.body.xRot += 0.25f * sleep;
        this.head.xRot += 0.45f * sleep;
        this.rightForearm.xRot += -0.6f * sleep;
        this.leftForearm.xRot += -0.8f * sleep;
        this.leftArm.zRot += -0.2f * sleep;
        this.mechRight.xRot += 0.6f * sleep;
        this.mechLeft.xRot += 0.6f * sleep;
        this.mechRightFore.xRot += 0.9f * sleep;
        this.mechLeftFore.xRot += 0.9f * sleep;

        // ------------------------------------------------------------ der Hieb: ein Stich mit der Pinzette, die rechte Zange stößt mit
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.6f) {
            float aim = Anim.bump(a, 0.14f, 0.18f, 0.28f);
            float stab = Anim.bump(a - 0.16f, 0.05f, 0.12f, 0.36f);
            this.rightArm.xRot += -1.0f * aim - 0.6f * stab;
            this.rightForearm.xRot += 0.3f * aim + 0.4f * stab;
            this.mechRightFore.xRot += 0.5f * stab;
            this.mechRight.xRot += -0.3f * aim + 0.4f * stab;
            this.body.xRot += 0.12f * stab;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Zeitsprung: er duckt sich (0,5 s), dann stoßen beide Zangen vor
                float crouch = Anim.bump(s, 0.3f, 0.45f, 0.55f);
                float strike = Anim.bump(s - 0.7f, 0.08f, 0.2f, 0.45f);
                this.body.xRot += 0.35f * crouch + 0.3f * strike;
                this.body.y += 1.2f * crouch;
                this.mechRight.xRot += 0.5f * strike;
                this.mechLeft.xRot += 0.5f * strike;
                this.mechRightFore.xRot += 0.6f * strike;
                this.mechLeftFore.xRot += 0.6f * strike;
                this.rightArm.xRot += -1.2f * strike;
            }
            case 2 -> {
                // Zeitstillstand: die Rechte hoch, die Handfläche nach vorn – und die Zeit steht
                float raise = Anim.bump(s, 0.6f, 1.2f, 1.5f);
                float halt = Anim.bump(s - 1.0f, 0.04f, 0.3f, 0.5f);
                this.rightArm.xRot += -2.2f * raise;
                this.rightArm.zRot += -0.2f * raise;
                this.rightForearm.xRot += 0.4f * raise;
                this.head.xRot += -0.15f * raise;
                this.body.xRot += -0.1f * raise + 0.1f * halt;
                this.mechRight.xRot += -0.4f * raise;
                this.mechLeft.xRot += -0.4f * raise;
                this.watchHand.zRot += -s * 4.0f * raise;
            }
            case 3 -> {
                // Zahnradregen: Arme und Zangen in die Höhe (1,1 s), dann herab
                float lift = Anim.bump(s, 0.7f, 1.05f, 1.15f);
                float hurl = Anim.bump(s - 1.08f, 0.06f, 0.3f, 0.6f);
                this.rightArm.xRot += -2.7f * lift + 0.6f * hurl;
                this.leftArm.xRot += -2.7f * lift + 0.6f * hurl;
                this.rightArm.zRot += -0.3f * lift;
                this.leftArm.zRot += 0.3f * lift;
                this.mechRight.xRot += -0.9f * lift + 0.5f * hurl;
                this.mechLeft.xRot += -0.9f * lift + 0.5f * hurl;
                this.mechRightFore.xRot += -0.8f * lift;
                this.mechLeftFore.xRot += -0.8f * lift;
                this.head.xRot += -0.4f * lift + 0.2f * hurl;
            }
            case 4 -> {
                // Aufziehsoldaten: die Zangen drehen große Schlüssel in der Luft, die Hände ziehen mit auf
                float wind = Anim.bump(s, 0.3f, 1.2f, 1.5f);
                float turn = Mth.sin(s * 9.0f);
                this.pincerRight.zRot += turn * 1.2f * wind;
                this.pincerLeft.zRot -= turn * 1.2f * wind;
                this.mechRightFore.xRot += -0.4f * wind;
                this.mechLeftFore.xRot += -0.4f * wind;
                this.rightArm.xRot += -1.1f * wind;
                this.leftArm.xRot += -1.1f * wind;
                this.rightForearm.yRot += turn * 0.6f * wind;
                this.leftForearm.yRot -= turn * 0.6f * wind;
            }
            case 5 -> {
                // Mitternachtsschlag: die Arme weit, der Kopf zurück, der Zeiger wirbelt – dann der Schlag
                float open = Anim.bump(s, 0.8f, 1.15f, 1.25f);
                float toll = Anim.bump(s - 1.2f, 0.05f, 0.2f, 0.5f);
                this.rightArm.zRot += 1.3f * open - 0.4f * toll;
                this.leftArm.zRot += -1.3f * open + 0.4f * toll;
                this.rightArm.xRot += -0.5f * open;
                this.leftArm.xRot += -0.5f * open;
                this.head.xRot += -0.5f * open + 0.3f * toll;
                this.body.xRot += -0.15f * open + 0.35f * toll;
                this.mechRight.zRot += 0.5f * open;
                this.mechLeft.zRot += -0.5f * open;
                this.watchHand.zRot += s * s * 12.0f * open;
            }
            default -> { }
        }
    }
}
