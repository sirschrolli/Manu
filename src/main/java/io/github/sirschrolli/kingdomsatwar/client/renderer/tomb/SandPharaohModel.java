package io.github.sirschrolli.kingdomsatwar.client.renderer.tomb;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Sandpharao: schlafend steht er aufrecht wie in seinem Sarkophag, Krummstab und Wedel über der Brust gekreuzt. Wach schlurft er
 * steif voran, die Arme nach vorn gestreckt wie jede Mumie, die losen Binden flattern. Der Hieb mit dem Krummstab; für die Sandsäulen
 * reckt er beide Arme empor und reißt sie herab; den Fluch spricht er mit dem Krummstab auf sein Opfer gerichtet; die Diener ruft er
 * mit ausgebreiteten Armen; den Spalt schlägt er mit dem Krummstab in den Boden; im Sandsturm dreht er sich.
 */
public class SandPharaohModel extends EntityModel<TombBossRenderState> {
    private final ModelPart body;
    private final ModelPart kilt;
    private final ModelPart strip;
    private final ModelPart head;
    private final ModelPart beard;
    private final ModelPart rightLappet;
    private final ModelPart leftLappet;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightStrip;
    private final ModelPart leftStrip;
    private final ModelPart crook;
    private final ModelPart flail;
    private final ModelPart beads;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public SandPharaohModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.kilt = this.body.getChild("kilt");
        this.strip = this.body.getChild("strip");
        this.head = this.body.getChild("head");
        this.beard = this.head.getChild("beard");
        this.rightLappet = this.head.getChild("right_lappet");
        this.leftLappet = this.head.getChild("left_lappet");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.rightStrip = this.rightArm.getChild("right_strip");
        this.leftStrip = this.leftArm.getChild("left_strip");
        this.crook = this.rightArm.getChild("crook");
        this.flail = this.leftArm.getChild("flail");
        this.beads = this.flail.getChild("flail_beads");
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

        // ------------------------------------------------------------ steifer Gang, die Binden flattern
        float step = Mth.cos(pos * 0.5f);
        this.rightLeg.xRot += step * 0.6f * speed;
        this.leftLeg.xRot -= step * 0.6f * speed;
        this.body.zRot += Mth.sin(pos * 0.5f) * 0.05f * speed + Mth.sin(t * 0.05f) * 0.02f * wake;
        this.body.y += Mth.sin(t * 0.06f) * 0.2f * wake;
        this.head.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Anim.DEG * wake;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.6f * wake;
        this.strip.xRot += Mth.sin(t * 0.19f) * 0.18f + speed * 0.45f;
        this.rightStrip.xRot += Mth.sin(t * 0.23f) * 0.25f + speed * 0.4f;
        this.leftStrip.xRot += Mth.sin(t * 0.21f + 1.2f) * 0.25f + speed * 0.4f;
        this.kilt.zRot += Mth.sin(pos * 0.5f) * 0.04f * speed;
        this.beads.xRot += Mth.sin(t * 0.15f) * 0.15f + speed * 0.3f;
        this.rightLappet.xRot += -speed * 0.1f;
        this.leftLappet.xRot += -speed * 0.1f;

        // wach: die Arme nach vorn gestreckt wie jede Mumie (beim Gehen leicht wiegend)
        float reach = wake * (state.special == 0 ? 1.0f : 0.4f);
        this.rightArm.xRot += (-1.35f + Mth.sin(pos * 0.5f) * 0.12f * speed) * reach;
        this.leftArm.xRot += (-1.35f - Mth.sin(pos * 0.5f) * 0.12f * speed) * reach;
        this.rightArm.yRot += -0.1f * reach;
        this.leftArm.yRot += 0.1f * reach;
        this.crook.xRot += 0.9f * reach;
        this.flail.xRot += 0.6f * reach;

        // schlafend: Krummstab und Wedel über der Brust gekreuzt
        this.rightArm.xRot += -0.95f * sleep;
        this.leftArm.xRot += -0.95f * sleep;
        this.rightArm.yRot += -0.75f * sleep;
        this.leftArm.yRot += 0.75f * sleep;
        this.rightArm.zRot += 0.25f * sleep;
        this.leftArm.zRot += -0.25f * sleep;
        this.head.xRot += 0.05f * sleep;

        // ------------------------------------------------------------ der Hieb mit dem Krummstab
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.7f) {
            float raise = Anim.bump(a, 0.15f, 0.2f, 0.32f);
            float strike = Anim.bump(a - 0.22f, 0.06f, 0.15f, 0.42f);
            this.rightArm.xRot += -1.0f * raise + 1.3f * strike;
            this.rightArm.zRot += 0.4f * raise;
            this.body.yRot += 0.3f * raise - 0.4f * strike;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Sandsäulen: beide Arme empor, dann herab
                float up = Anim.bump(s, 0.4f, 0.5f, 1.0f);
                float down = Anim.bump(s - 1.0f, 0.06f, 0.2f, 0.5f);
                this.rightArm.xRot += -2.6f * up + 1.2f * down;
                this.leftArm.xRot += -2.6f * up + 1.2f * down;
                this.rightArm.zRot += 0.3f * up;
                this.leftArm.zRot += -0.3f * up;
                this.head.xRot += -0.35f * up + 0.2f * down;
                this.body.xRot += -0.1f * up + 0.2f * down;
            }
            case 2 -> {
                // Fluch: den Krummstab auf sein Opfer gerichtet, den Wedel erhoben
                float point = Anim.bump(s, 0.3f, 0.9f, 1.3f);
                this.rightArm.xRot += -1.55f * point;
                this.rightArm.yRot += 0.15f * point;
                this.leftArm.xRot += -2.2f * point;
                this.leftArm.zRot += -0.35f * point;
                this.head.zRot += 0.15f * point;
                this.crook.xRot += 0.4f * point;
            }
            case 3 -> {
                // Diener des Grabes: die Arme ausgebreitet, der Kopf in den Nacken
                float call = Anim.bump(s, 0.4f, 0.9f, 1.4f);
                this.rightArm.zRot += 1.2f * call;
                this.leftArm.zRot += -1.2f * call;
                this.rightArm.xRot += -0.6f * call;
                this.leftArm.xRot += -0.6f * call;
                this.head.xRot += -0.5f * call;
                this.body.xRot += -0.12f * call;
            }
            case 4 -> {
                // Spalt der Wüste: der Krummstab hoch – und in den Boden geschlagen
                float raise = Anim.bump(s, 0.3f, 0.25f, 0.6f);
                float slam = Anim.bump(s - 0.55f, 0.06f, 0.6f, 0.9f);
                this.rightArm.xRot += -2.8f * raise + 2.2f * slam;
                this.body.xRot += -0.15f * raise + 0.45f * slam;
                this.head.xRot += 0.2f * slam;
                this.rightLeg.xRot += -0.3f * slam;
            }
            case 5 -> {
                // Sandsturm: ausgebreitete Arme, er dreht sich
                float spread = Anim.bump(s, 0.25f, 1.3f, 1.8f);
                this.rightArm.zRot += 1.45f * spread;
                this.leftArm.zRot += -1.45f * spread;
                this.body.yRot += s * 8.0f * spread;
                this.strip.xRot += 0.6f * spread;
                this.rightStrip.zRot += 0.5f * spread;
                this.leftStrip.zRot += -0.5f * spread;
            }
            default -> { }
        }
        this.beard.xRot += Mth.sin(t * 0.07f) * 0.03f;
    }
}
