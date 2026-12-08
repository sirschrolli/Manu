package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Funkenkobold: hüpft mehr, als dass er läuft, die Ohren wippen, der Schwanz mit der Funkenquaste peitscht. Für den Funken holt die
 * Rechte über die Schulter aus und schleudert; vor dem Rückzugssprung duckt er sich und schnellt zurück.
 */
public class SparkImpModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart rightShin;
    private final ModelPart leftLeg;
    private final ModelPart leftShin;
    private final ModelPart tail;
    private final ModelPart tailTip;

    public SparkImpModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.rightEar = this.head.getChild("right_ear");
        this.leftEar = this.head.getChild("left_ear");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.body.getChild("left_arm");
        this.rightLeg = this.body.getChild("right_leg");
        this.rightShin = this.rightLeg.getChild("right_shin");
        this.leftLeg = this.body.getChild("left_leg");
        this.leftShin = this.leftLeg.getChild("left_shin");
        this.tail = this.body.getChild("tail");
        this.tailTip = this.tail.getChild("tail_tip");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        float step = Mth.cos(pos * 0.9f);
        this.rightLeg.xRot += step * 1.0f * speed;
        this.leftLeg.xRot -= step * 1.0f * speed;
        this.rightShin.xRot += Math.max(0.0f, -step) * 0.6f * speed;
        this.leftShin.xRot += Math.max(0.0f, step) * 0.6f * speed;
        this.rightArm.xRot -= step * 0.8f * speed;
        this.leftArm.xRot += step * 0.8f * speed;
        this.body.y += -Math.abs(Mth.sin(pos * 0.9f)) * 1.4f * speed + Mth.sin(t * 0.15f) * 0.2f;
        this.head.yRot += Mth.clamp(state.yRot, -60.0f, 60.0f) * Anim.DEG;
        this.head.xRot += Mth.clamp(state.xRot, -35.0f, 35.0f) * Anim.DEG * 0.8f;
        this.head.zRot += Mth.sin(t * 0.11f) * 0.06f;
        this.rightEar.zRot += Mth.sin(t * 0.2f) * 0.1f + speed * 0.2f;
        this.leftEar.zRot -= Mth.sin(t * 0.2f + 0.7f) * 0.1f + speed * 0.2f;
        this.tail.yRot += Mth.sin(t * 0.17f) * 0.35f;
        this.tailTip.yRot += Mth.sin(t * 0.17f - 0.9f) * 0.45f;
        this.tail.xRot += Mth.sin(t * 0.13f) * 0.1f - speed * 0.2f;

        // ------------------------------------------------------------ Funke: über die Schulter ausholen und schleudern
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 0.8f) {
            float wind = Anim.bump(b, 0.28f, 0.36f, 0.42f);
            float throwing = Anim.bump(b - 0.38f, 0.05f, 0.15f, 0.36f);
            this.rightArm.xRot += -2.4f * wind - 1.2f * throwing;
            this.rightArm.zRot += 0.3f * wind;
            this.rightForearm.xRot += -0.8f * wind + 0.4f * throwing;
            this.body.yRot += 0.3f * wind - 0.35f * throwing;
            this.leftArm.xRot += -0.5f * wind;
        }

        // ------------------------------------------------------------ Rückzugssprung: ducken, dann zurück schnellen
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 0.6f) {
            float crouch = Anim.bump(c, 0.06f, 0.1f, 0.16f);
            float jump = Anim.bump(c - 0.1f, 0.06f, 0.25f, 0.45f);
            this.body.y += 1.5f * crouch;
            this.body.xRot += -0.4f * jump;
            this.rightLeg.xRot += -0.6f * crouch + 0.5f * jump;
            this.leftLeg.xRot += -0.6f * crouch + 0.5f * jump;
            this.rightArm.xRot += -1.0f * jump;
            this.leftArm.xRot += -1.0f * jump;
        }
    }
}
