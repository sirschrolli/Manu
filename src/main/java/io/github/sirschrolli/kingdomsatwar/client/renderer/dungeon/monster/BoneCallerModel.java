package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Knochenrufer: schreitet steif, der Stab setzt mit auf, die Kutte schwingt, die Ärmelfetzen wehen. Für die Knochensplitter reißt er
 * die freie Linke zurück und schleudert sie vor; zum Rufen hebt er den Stab mit beiden Händen hoch und stößt ihn auf den Boden; beim
 * Entrücken krümmt er sich zusammen.
 */
public class BoneCallerModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart hoodTip;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightRag;
    private final ModelPart leftRag;
    private final ModelPart staff;
    private final ModelPart robe;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public BoneCallerModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.hoodTip = this.head.getChild("hood_tip");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.chest.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightRag = this.rightArm.getChild("right_rag");
        this.leftRag = this.leftArm.getChild("left_rag");
        this.staff = this.rightForearm.getChild("staff");
        this.robe = this.body.getChild("robe");
        this.rightLeg = this.body.getChild("right_leg");
        this.leftLeg = this.body.getChild("left_leg");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        float step = Mth.cos(pos * 0.6662f);
        this.rightLeg.xRot += step * 0.8f * speed;
        this.leftLeg.xRot -= step * 0.8f * speed;
        this.leftArm.xRot += step * 0.5f * speed;
        this.rightArm.xRot -= step * 0.15f * speed;
        this.robe.xRot += -Math.abs(step) * 0.12f * speed + 0.08f * speed;
        this.chest.xRot += Mth.sin(t * 0.05f) * 0.025f;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * 0.9f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.8f;
        this.hoodTip.xRot += Mth.sin(t * 0.08f) * 0.06f + 0.2f * speed;
        this.rightRag.xRot += Mth.sin(t * 0.1f) * 0.12f + 0.3f * speed;
        this.leftRag.xRot += Mth.sin(t * 0.1f + 1.3f) * 0.12f + 0.3f * speed;

        // ------------------------------------------------------------ Knochensplitter: die Linke holt aus und schleudert
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.2f) {
            float wind = Anim.bump(b, 0.45f, 0.62f, 0.72f);
            float fling = Anim.bump(b - 0.66f, 0.06f, 0.2f, 0.45f);
            this.leftArm.xRot += 0.4f * wind - 1.6f * fling;
            this.leftArm.zRot += -0.6f * wind + 0.2f * fling;
            this.leftForearm.xRot += -0.6f * wind + 0.3f * fling;
            this.chest.yRot += -0.35f * wind + 0.3f * fling;
            this.head.xRot += 0.1f * fling;
        }

        // ------------------------------------------------------------ Rufen: der Stab hoch – und auf den Boden
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 1.9f) {
            float lift = Anim.bump(c, 0.9f, 1.2f, 1.32f);
            float strike = Anim.bump(c - 1.25f, 0.06f, 0.3f, 0.6f);
            this.rightArm.xRot += -1.3f * lift - 0.2f * strike;
            this.rightArm.zRot += -0.3f * lift;
            this.staff.xRot += 1.0f * lift;
            this.leftArm.xRot += -1.6f * lift;
            this.leftArm.zRot += 0.5f * lift;
            this.chest.xRot += -0.25f * lift + 0.3f * strike;
            this.head.xRot += -0.35f * lift + 0.25f * strike;
            this.body.y += 0.8f * strike;
        }

        // ------------------------------------------------------------ Entrücken: krümmt sich zusammen
        float d = Anim.seconds(state.skills[2], t);
        if (d >= 0.0f && d < 0.5f) {
            float hunch = Anim.bump(d, 0.12f, 0.2f, 0.4f);
            this.chest.xRot += 0.5f * hunch;
            this.leftArm.xRot += -0.8f * hunch;
            this.leftArm.zRot += 0.5f * hunch;
            this.head.xRot += 0.3f * hunch;
        }
    }
}
