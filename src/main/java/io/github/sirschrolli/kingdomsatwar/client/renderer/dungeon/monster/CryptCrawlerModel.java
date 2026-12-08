package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Gruftkriecher: hetzt im Kreuzgang (rechter Arm mit linkem Bein), der Kopf pendelt, der Kiefer mahlt. Beim Biss reißt er den Kiefer
 * auf und stößt den Kopf vor; vor dem Sprung duckt er sich tief, dann streckt er Arme und Krallen weit nach vorn. An einer Wand richtet
 * er sich auf.
 */
public class CryptCrawlerModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart hips;
    private final ModelPart ragBack;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart rightShin;
    private final ModelPart leftLeg;
    private final ModelPart leftShin;

    public CryptCrawlerModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.hips = this.body.getChild("hips");
        this.ragBack = this.hips.getChild("rag_back");
        this.neck = this.body.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightLeg = this.hips.getChild("right_leg");
        this.rightShin = this.rightLeg.getChild("right_shin");
        this.leftLeg = this.hips.getChild("left_leg");
        this.leftShin = this.leftLeg.getChild("left_shin");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        // ------------------------------------------------------------ Kreuzgang
        float stride = Mth.cos(pos * 0.9f) * speed;
        this.rightArm.xRot += stride * 0.75f;
        this.leftArm.xRot -= stride * 0.75f;
        this.rightForearm.xRot += Math.max(0.0f, -stride) * 0.5f;
        this.leftForearm.xRot += Math.max(0.0f, stride) * 0.5f;
        this.leftLeg.xRot += stride * 0.7f;
        this.rightLeg.xRot -= stride * 0.7f;
        this.leftShin.xRot += Math.max(0.0f, stride) * 0.4f;
        this.rightShin.xRot += Math.max(0.0f, -stride) * 0.4f;
        this.body.y += Math.abs(Mth.sin(pos * 0.9f)) * -0.8f * speed;
        this.body.zRot += Mth.sin(pos * 0.9f) * 0.08f * speed;
        this.hips.zRot -= Mth.sin(pos * 0.9f) * 0.1f * speed;
        // der Kopf: Blick, ein lauerndes Pendeln, der Kiefer mahlt
        this.neck.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Anim.DEG * 0.5f;
        this.head.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Anim.DEG * 0.5f + Mth.sin(t * 0.07f) * 0.08f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.6f;
        this.jaw.xRot += Math.max(0.0f, Mth.sin(t * 0.21f)) * 0.18f;
        this.ragBack.xRot += 0.2f * speed + Mth.sin(t * 0.09f) * 0.05f;
        this.body.xRot += Mth.sin(t * 0.08f) * 0.025f;

        // ------------------------------------------------------------ Biss: Kiefer auf, Kopf vor
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.5f) {
            float open = Anim.bump(a, 0.12f, 0.2f, 0.32f);
            float snap = Anim.bump(a - 0.16f, 0.05f, 0.1f, 0.3f);
            this.jaw.xRot += 0.75f * open;
            this.neck.xRot += -0.35f * open + 0.25f * snap;
            this.head.xRot += -0.3f * open + 0.15f * snap;
            this.body.z += -1.5f * snap;
            this.rightArm.xRot += -0.9f * snap;
        }

        // ------------------------------------------------------------ Sprung: ducken, dann strecken
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.2f) {
            float crouch = Anim.bump(b, 0.25f, 0.38f, 0.45f);
            float leap = Anim.bump(b - 0.38f, 0.08f, 0.5f, 0.8f);
            this.body.y += 2.0f * crouch - 1.0f * leap;
            this.body.xRot += 0.15f * crouch - 0.3f * leap;
            this.rightLeg.xRot += -0.5f * crouch + 0.9f * leap;
            this.leftLeg.xRot += -0.5f * crouch + 0.9f * leap;
            this.rightShin.xRot += 0.5f * crouch - 0.6f * leap;
            this.leftShin.xRot += 0.5f * crouch - 0.6f * leap;
            this.rightArm.xRot += 0.3f * crouch - 1.6f * leap;
            this.leftArm.xRot += 0.3f * crouch - 1.6f * leap;
            this.rightForearm.xRot += -0.4f * leap;
            this.leftForearm.xRot += -0.4f * leap;
            this.jaw.xRot += 0.6f * leap;
        }

        // ------------------------------------------------------------ an der Wand: aufgerichtet
        if (state.climbing) {
            this.body.xRot += -0.9f;
            this.rightArm.xRot += -0.8f + stride * 0.4f;
            this.leftArm.xRot += -0.8f - stride * 0.4f;
        }
    }
}
